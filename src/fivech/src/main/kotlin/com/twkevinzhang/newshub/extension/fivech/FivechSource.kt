package com.twkevinzhang.newshub.extension.fivech

import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.extension_api.SessionAwareSource
import com.twkevinzhang.extension_api.SourceRuntime
import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.extension_api.model.BoardCatalogCoverage
import com.twkevinzhang.extension_api.model.BoardCategory
import com.twkevinzhang.extension_api.model.BoardPage
import com.twkevinzhang.extension_api.model.BoardPageRequest
import com.twkevinzhang.extension_api.model.Thread
import com.twkevinzhang.extension_api.model.ThreadSummary
import com.twkevinzhang.extension_api.model.ThreadSummaryPage
import com.twkevinzhang.extension_api.model.ThreadSummaryPageRequest
import com.twkevinzhang.newshub.extension.runtime.BoardCatalogPaging
import com.twkevinzhang.newshub.extension.runtime.BoardCatalogSnapshotCache
import com.twkevinzhang.newshub.extension.runtime.CatalogSnapshot
import com.twkevinzhang.newshub.extension.runtime.SourceSiteUnavailableException
import com.twkevinzhang.newshub.extension.runtime.brokerBackedHttpClient
import com.twkevinzhang.newshub.extension.runtime.requireSourceSuccess
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private const val MENU_URL = "https://menu.5ch.io/bbsmenu.json"
private const val PAGE_SIZE = 30
private const val HEADLINE_HOST = "headline.5ch.io"
private val ORIGINAL_THREAD = Regex("""つづきはこちらです\s*<br>\s*(https://[a-z0-9.]+/test/read\.cgi/\w+/\d+/)""")

class FivechSource : SessionAwareSource {
    private lateinit var client: OkHttpClient
    private val menuCache = BoardCatalogSnapshotCache<List<Category>>()

    override val id = "com.twkevinzhang.newshub.extension.fivech"
    override val name = "5ch"
    override val language = "ja"
    override val version = 1
    override val iconUrl: String = "https://egg.5ch.io/favicon.ico"
    override val defaultTimelineImage = ImageQuality.THUMBNAIL
    override val defaultDetailImage = ImageQuality.THUMBNAIL
    override val needsLogin = false

    override fun onAttach(runtime: SourceRuntime) {
        client = runtime.brokerBackedHttpClient()
    }

    override suspend fun getBoardCategories(): List<BoardCategory> =
        menu(epoch = null, refresh = false).value.map { BoardCategory(it.name, it.name) }

    override suspend fun getBoardPage(request: BoardPageRequest): BoardPage {
        val snapshot = menu(request.contextEpoch, request.refresh)
        val categoryId = request.query.categoryId
        val query = request.query.text.trim()
        val matches = snapshot.value
            .filter { categoryId == null || it.name == categoryId }
            .flatMap(Category::boards)
            // A board listed under several categories appears once.
            .distinctBy(Board::url)
            .filter {
                query.isEmpty() || it.name.contains(query, ignoreCase = true) ||
                    it.url.contains(query, ignoreCase = true)
            }
        return BoardCatalogPaging.page(matches, request, snapshot)
    }

    override suspend fun getThreadSummaries(board: Board, page: Int): List<ThreadSummary> =
        summaries(board).drop((page.coerceAtLeast(1) - 1) * PAGE_SIZE).take(PAGE_SIZE)

    override suspend fun getThreadSummaryPage(request: ThreadSummaryPageRequest): ThreadSummaryPage {
        require(request.filters.isEmpty()) { "5ch has no feed filters" }
        val page = request.pageToken?.let {
            requireNotNull(it.toIntOrNull()?.takeIf { number -> number > 1 }) { "Invalid 5ch page token" }
        } ?: 1
        val all = summaries(request.board)
        return ThreadSummaryPage(
            all.drop((page - 1) * PAGE_SIZE).take(PAGE_SIZE),
            if (all.size > page * PAGE_SIZE) (page + 1).toString() else null,
        )
    }

    override suspend fun getThread(summary: ThreadSummary): Thread {
        val url = currentDomain(summary.id)
        val thread = DatParser.parse(fetchFullDat(url))
        return Thread(id = summary.id, url = url, title = thread.title ?: summary.title, posts = thread.posts)
    }

    override suspend fun getBoardWebUrl(board: Board): String = currentDomain(board.url)

    override suspend fun getWebUrl(summary: ThreadSummary): String {
        val url = currentDomain(summary.id)
        val uri = URI(url)
        if (uri.host != HEADLINE_HOST) return url
        // Headline boards are digests: their threads have a dat but no page, only a pointer to the original.
        return originalThreadUrl(fetchDat(url)) ?: "https://$HEADLINE_HOST/${address(uri).first}/"
    }

    /** The dat holding every reply: a headline thread's own dat only quotes the original. */
    private suspend fun fetchFullDat(threadUrl: String): String {
        val dat = fetchDat(threadUrl)
        if (URI(threadUrl).host != HEADLINE_HOST) return dat
        val original = originalThreadUrl(dat) ?: return dat
        return try {
            fetchDat(original)
        } catch (error: SourceSiteUnavailableException) {
            if (error.statusCode != 404) throw error
            dat
        }
    }

    private fun originalThreadUrl(dat: String): String? =
        ORIGINAL_THREAD.find(dat)?.groupValues?.get(1)?.takeIf { URI(it).host in ALLOWED_HOSTS }

    /** Board name and thread key of https://{host}/test/read.cgi/{board}/{key}/. */
    private fun address(uri: URI): Pair<String, String> {
        val segments = uri.path.split('/').filter { it.isNotEmpty() }
        require(segments.size >= 4 && segments[1] == "read.cgi") { "Not a 5ch thread address" }
        return segments[2] to segments[3]
    }

    private suspend fun fetchDat(threadUrl: String): String {
        val uri = URI(threadUrl)
        val (boardName, key) = address(uri)
        val base = "https://${uri.host}/$boardName"
        return try {
            fetch("$base/dat/$key.dat")
        } catch (error: SourceSiteUnavailableException) {
            if (error.statusCode != 404) throw error
            // Threads that have dropped off the board move to the archive.
            fetch("$base/oyster/${key.take(4)}/$key.dat")
        }
    }

    private suspend fun menu(epoch: String?, refresh: Boolean): CatalogSnapshot<List<Category>> =
        menuCache.get(epoch, refresh) {
            val json = fetch(MENU_URL, Charsets.UTF_8)
            // Content-derived: continuation tokens stay valid when the menu is reloaded unchanged.
            CatalogSnapshot(
                value = BoardMenuParser.parse(json, id),
                version = json.hashCode().toString(),
                updatedAtMillis = System.currentTimeMillis(),
                coverage = BoardCatalogCoverage.AVAILABLE,
            )
        }

    private suspend fun summaries(board: Board): List<ThreadSummary> =
        SubjectParser.parse(fetch(currentDomain(board.url) + "subject.txt"), board, id)

    private suspend fun fetch(url: String, charset: java.nio.charset.Charset = FIVECH_CHARSET): String =
        withContext(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).build()).execute().requireSourceSuccess().use {
                String(requireNotNull(it.body).bytes(), charset)
            }
        }
}
