package tw.kevinzhang.newshub.extension.twocat.komica2

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import ru.gildor.coroutines.okhttp.await
import tw.kevinzhang.extension_api.SessionAwareSource
import tw.kevinzhang.extension_api.SourceRuntime
import tw.kevinzhang.extension_api.model.Post
import tw.kevinzhang.extension_api.model.BoardCategory
import tw.kevinzhang.extension_api.model.BoardPage
import tw.kevinzhang.extension_api.model.BoardPageRequest
import tw.kevinzhang.extension_api.model.Thread
import tw.kevinzhang.extension_api.model.ThreadSummary
import tw.kevinzhang.extension_api.model.Paragraph
import tw.kevinzhang.extension_api.model.WebPageRequest
import tw.kevinzhang.newshub.extension.twocat.komica2.pixmicat.Komica2PixmicatEngine
import tw.kevinzhang.newshub.extension.twocat.komica2.model.Komica2TwocatBoards
import tw.kevinzhang.newshub.extension.twocat.komica2.model.TwocatGatedBoard
import tw.kevinzhang.newshub.extension.twocat.komica2.session.ENTRY_REFERER
import tw.kevinzhang.newshub.extension.twocat.komica2.session.TwocatBoardSession
import tw.kevinzhang.newshub.extension.twocat.komica2.session.summariesUrl
import tw.kevinzhang.newshub.extension.twocat.komica2.session.threadUrl
import tw.kevinzhang.newshub.extension.twocat.komica2.session.gatedVideoThumbnail
import tw.kevinzhang.newshub.extension.twocat.komica2.session.parseViewerVideoUrl
import tw.kevinzhang.newshub.extension.twocat.komica2.session.VIEWER_REFERER
import okhttp3.Request
import tw.kevinzhang.extension_api.model.Board as ExtBoard
import tw.kevinzhang.newshub.extension.runtime.brokerBackedHttpClient
import tw.kevinzhang.newshub.extension.runtime.requireSourceSuccess

class Komica2TwocatSource : SessionAwareSource {
    override val id = Komica2TwocatBoards.SOURCE_ID
    override val name = "Komica2 Twocat"
    override val language = "zh-TW"
    override val version = 11
    override val iconUrl = "https://2cat.uk/futaba.ico"
    override val alwaysUseRawImage = false
    override val needsLogin = false

    private lateinit var client: OkHttpClient
    private lateinit var session: TwocatBoardSession
    private val engine = Komica2PixmicatEngine()

    override fun onAttach(runtime: SourceRuntime) {
        client = runtime.brokerBackedHttpClient()
        session = TwocatBoardSession(client)
    }

    override suspend fun getBoardCategories(): List<BoardCategory> = emptyList()

    override suspend fun getBoardPage(request: BoardPageRequest): BoardPage {
        val query = request.query.text.trim()
        val categoryBoards = if (request.query.categoryId == null) Komica2TwocatBoards.all else emptyList()
        val filtered = categoryBoards.filter { query.isEmpty() || it.name.contains(query, ignoreCase = true) }
        val offset = request.pageToken?.toIntOrNull() ?: 0
        require(offset >= 0) { "Invalid board page token: ${request.pageToken}" }
        val boards = filtered.drop(offset).take(request.pageSize)
        val nextOffset = offset + boards.size
        return BoardPage(boards, nextOffset.takeIf { it < filtered.size }?.toString())
    }

    override suspend fun getThreadSummaries(
        board: ExtBoard,
        page: Int,
    ): List<ThreadSummary> = withContext(Dispatchers.IO) {
        val supportedBoard = Komica2TwocatBoards.all.first { it.url == board.url }
        val gated = Komica2TwocatBoards.gated(supportedBoard.url)
        val (req, response) = if (gated == null) {
            val req = engine.createThreadSummariesRequestBuilder(supportedBoard)
                .setPage(page)
                .build()
            req to client.newCall(req).await().requireSourceSuccess()
        } else {
            fetchGated(gated) { decoy -> gated.summariesUrl(decoy, page) }
        }

        val parser = engine.createThreadSummariesParser(engine.createUrlParser())
        parser.parse(response.body!!, req).map { parsed ->
            // A summary card would try to play the viewer page, so gated videos stay thumbnails here.
            val post = parsed.copy(content = parsed.content.map { it.asGatedVideoThumbnail() ?: it })
            ThreadSummary(
                sourceId = id,
                boardUrl = engine.normalizeUrl(board.url.toHttpUrl()),
                id = gated?.let { "https://2cat.uk/${it.slug}/?res=${post.id}" }
                    ?: engine.normalizeUrl(post.url.toHttpUrl()),
                title = post.title,
                author = post.poster,
                createdAt = post.createdAt,
                commentCount = post.replies,
                thumbnail = post.content.filterIsInstance<Paragraph.ImageInfo>().firstOrNull()?.thumb,
                rawImage = post.content.filterIsInstance<Paragraph.ImageInfo>().firstOrNull()?.raw,
                previewContent = post.content.map { it },
                replyCount = post.replies.takeIf { it > 0 },
            )
        }
    }

    override suspend fun getThread(summary: ThreadSummary): Thread = withContext(Dispatchers.IO) {
        val supportedBoard = Komica2TwocatBoards.all.first { it.url == summary.boardUrl }
        val gated = Komica2TwocatBoards.gated(supportedBoard.url)
        val (req, response) = if (gated == null) {
            val req = engine.createThreadRequestBuilder(supportedBoard)
                .setUrl(summary.id.toHttpUrl())
                .build()
            req to client.newCall(req).await().requireSourceSuccess()
        } else {
            fetchGated(gated) { decoy -> gated.threadUrl(decoy, summary.id) }
        }

        val parser = engine.createThreadParser(engine.createUrlParser())
        val posts = parser.parse(response.body!!, req)
        Thread(
            id = summary.id,
            url = if (gated != null) summary.boardUrl else summary.id,
            title = summary.title,
            posts = posts.map { post ->
                Post(
                    id = post.id,
                    author = post.poster,
                    createdAt = post.createdAt,
                    thumbnail = post.content.firstNotNullOfOrNull { (it.asGatedVideoThumbnail() ?: it as? Paragraph.ImageInfo)?.thumb },
                    content = post.content.map { it.resolveGatedVideo().withRawImageOnly() },
                    comments = post.comments,
                    replyCount = post.replies.takeIf { it > 0 },
                )
            },
        )
    }

    /** Gated threads only open inside a bound 2cat.uk session, so the browser gets the board entry. */
    override suspend fun getWebUrl(summary: ThreadSummary): String =
        if (Komica2TwocatBoards.gated(summary.boardUrl) != null) summary.boardUrl else summary.id

    /**
     * Gated threads live under the bound session's decoy path, so the binding is verified first and
     * the WebView opens that exact thread with the Host-installed session and the entry Referer.
     */
    override suspend fun getWebPageRequest(summary: ThreadSummary): WebPageRequest =
        withContext(Dispatchers.IO) {
            val gated = Komica2TwocatBoards.gated(summary.boardUrl)
                ?: return@withContext WebPageRequest(summary.id)
            val (request, response) = fetchGated(gated) { decoy -> gated.threadUrl(decoy, summary.id) }
            response.close()
            WebPageRequest(request.url.toString(), referer = ENTRY_REFERER)
        }

    /** Thread content shows the original; the app prefers a thumbnail when present, which looks blurry. */
    private fun Paragraph.withRawImageOnly(): Paragraph =
        (this as? Paragraph.ImageInfo)?.let { Paragraph.ImageInfo(thumb = null, raw = it.raw) } ?: this

    private fun Paragraph.asGatedVideoThumbnail(): Paragraph.ImageInfo? =
        (this as? Paragraph.VideoInfo)?.url?.let(::gatedVideoThumbnail)?.let { Paragraph.ImageInfo(it, it) }

    /** Swaps a gated video's viewer page for the cached file; the thumbnail stands in when that fails. */
    /**
     * The viewer answers 404 unless the Referer is 2cat.uk, and the CDN caches that 404 for every
     * client regardless of Referer; a cache-busting query reaches the origin past such a stale miss.
     */
    private suspend fun Paragraph.resolveGatedVideo(): Paragraph {
        val fallback = asGatedVideoThumbnail() ?: return this
        val viewer = (this as Paragraph.VideoInfo).url
        val video = fetchViewer(viewer)
            ?: fetchViewer("$viewer?_=${System.currentTimeMillis()}")
        return video?.let { Paragraph.VideoInfo(it) } ?: fallback
    }

    private suspend fun fetchViewer(url: String): String? = runCatching {
        val request = Request.Builder().url(url).header("Referer", VIEWER_REFERER).build()
        client.newCall(request).await().use { response ->
            if (response.isSuccessful) parseViewerVideoUrl(response.body!!.string()) else null
        }
    }.getOrNull()

    private suspend fun fetchGated(
        board: TwocatGatedBoard,
        url: (decoy: String) -> okhttp3.HttpUrl,
    ): Pair<Request, okhttp3.Response> {
        var request: Request? = null
        val response = session.withBoard(board) { decoy ->
            Request.Builder().url(url(decoy)).build()
                .also { request = it }
                .let { client.newCall(it).await() }
        }
        return checkNotNull(request) to response
    }
}
