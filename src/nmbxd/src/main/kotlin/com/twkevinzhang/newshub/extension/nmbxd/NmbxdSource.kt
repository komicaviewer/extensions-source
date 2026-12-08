package com.twkevinzhang.newshub.extension.nmbxd

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import com.twkevinzhang.extension_api.AuthSpec
import com.twkevinzhang.extension_api.AuthenticatedSource
import com.twkevinzhang.extension_api.AuthenticationRequiredException
import com.twkevinzhang.extension_api.AuthenticationSession
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.extension_api.SourceRuntime
import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.extension_api.model.BoardCatalogCoverage
import com.twkevinzhang.extension_api.model.BoardCatalogInfo
import com.twkevinzhang.extension_api.model.BoardCatalogMode
import com.twkevinzhang.extension_api.model.BoardCategory
import com.twkevinzhang.extension_api.model.BoardPage
import com.twkevinzhang.extension_api.model.BoardPageRequest
import com.twkevinzhang.extension_api.model.Paragraph
import com.twkevinzhang.extension_api.model.Post
import com.twkevinzhang.extension_api.model.Thread
import com.twkevinzhang.extension_api.model.ThreadPage
import com.twkevinzhang.extension_api.model.ThreadPageMetadata
import com.twkevinzhang.extension_api.model.ThreadSummary
import com.twkevinzhang.extension_api.model.ThreadSummaryPage
import com.twkevinzhang.extension_api.model.ThreadSummaryPageRequest
import com.twkevinzhang.newshub.extension.runtime.brokerBackedHttpClient
import java.io.IOException

class NmbxdSource : AuthenticatedSource {
    private lateinit var api: NmbxdApi
    private var authenticationSession: AuthenticationSession? = null
    private val catalogMutex = Mutex()
    private var catalog: Catalog? = null
    private val refPreviews = LinkedHashMap<Long, String?>()

    constructor()

    internal constructor(api: NmbxdApi, authenticationSession: AuthenticationSession? = null) {
        this.api = api
        this.authenticationSession = authenticationSession
    }

    override val id = SOURCE_ID
    override val name = "X岛"
    override val language = "zh-CN"
    override val version = 3
    override val iconUrl = "https://www.nmbxd1.com/favicon.ico"
    override val defaultTimelineImage = ImageQuality.THUMBNAIL
    override val defaultDetailImage = ImageQuality.ORIGINAL
    override val needsLogin = false

    /** Anonymous reading works for most forums; a 饼干 unlocks permission-level-2 forums. */
    override val authSpec = AuthSpec.WebCookie(
        loginUrl = "https://www.nmbxd1.com/Member/User/Index/login.html",
        allowedHosts = setOf("www.nmbxd1.com"),
        cookieOrigins = setOf("https://www.nmbxd1.com"),
    )

    override fun onAttach(runtime: SourceRuntime) {
        api = NmbxdApi(runtime.brokerBackedHttpClient())
        authenticationSession = runtime.authentication
    }

    override suspend fun getBoardCategories(): List<BoardCategory> = loadCatalog(refresh = false).categories

    override suspend fun getBoardPage(request: BoardPageRequest): BoardPage {
        val loaded = loadCatalog(request.refresh)
        val text = request.query.text.trim()
        val matching = loaded.entries.filter { entry ->
            (request.query.categoryId == null || entry.categoryId == request.query.categoryId) &&
                (text.isEmpty() || entry.board.name.contains(text, ignoreCase = true) ||
                    entry.board.description.orEmpty().contains(text, ignoreCase = true))
        }
        val offset = request.pageToken?.toIntOrNull()?.takeIf { it >= 0 }
            ?: if (request.pageToken == null) 0 else throw IllegalArgumentException("Invalid board page token")
        val boards = matching.drop(offset).take(request.pageSize).map { it.board }
        val next = offset + boards.size
        return BoardPage(
            boards = boards,
            nextPageToken = next.takeIf { it < matching.size }?.toString(),
            catalogInfo = BoardCatalogInfo(
                mode = BoardCatalogMode.CATALOG,
                coverage = BoardCatalogCoverage.AVAILABLE,
                contextEpoch = request.contextEpoch,
            ),
        )
    }

    override suspend fun getThreadSummaries(board: Board, page: Int): List<ThreadSummary> =
        fetchFeed(board, page).map { it.toSummary(board.url) }

    /**
     * Page tokens are `"{page}:{firstIdOfPreviousPage}"`. X岛 answers any page past the last
     * one with the last page again, so a repeated first id ends the feed.
     */
    override suspend fun getThreadSummaryPage(request: ThreadSummaryPageRequest): ThreadSummaryPage {
        if (request.filters.isNotEmpty()) throw UnsupportedOperationException("X岛 has no feed filters")
        val (page, previousFirstId) = request.pageToken?.let(::decodeFeedToken) ?: (1 to null)
        val posts = fetchFeed(request.board, page)
        if (posts.isEmpty() || posts.first().id == previousFirstId) return ThreadSummaryPage(emptyList(), null)
        val maxPage = (NmbxdBoards.parseBoardUrl(request.board.url) as? NmbBoardRef.Timeline)
            ?.let { timeline -> loadCatalog(refresh = false).timelineMaxPages[timeline.id] }
        val hasNext = maxPage == null || page < maxPage
        return ThreadSummaryPage(
            summaries = posts.map { it.toSummary(request.board.url) },
            nextPageToken = if (hasNext) "${page + 1}:${posts.first().id}" else null,
        )
    }

    override suspend fun getThread(summary: ThreadSummary): Thread {
        val page = getThreadPage(summary, pageToken = null)
        val metadata = checkNotNull(page.metadata) { "X岛 first thread page must include metadata" }
        return Thread(id = metadata.id, url = metadata.url, title = metadata.title, posts = page.posts)
    }

    override suspend fun getThreadPage(summary: ThreadSummary, pageToken: String?): ThreadPage {
        require(summary.sourceId == id) { "Unexpected source id: ${summary.sourceId}" }
        val tid = summary.id.toLongOrNull()?.takeIf { it > 0 } ?: throw IOException("Invalid X岛 thread id: ${summary.id}")
        val page = pageToken?.let { token -> token.toIntOrNull()?.takeIf { it > 1 } ?: throw IllegalArgumentException("Invalid thread page token") } ?: 1
        val thread = withAuthenticationExpiry { api.thread(tid, page) }
        val replies = thread.replies.orEmpty().filter { it.id != TIPS_POST_ID }
        val raw = if (page == 1) listOf(thread) + replies else replies
        val posts = withReplyPreviews(raw.map { it.toPost() })
        return ThreadPage(
            posts = posts,
            nextPageToken = if (replies.isEmpty()) null else (page + 1).toString(),
            metadata = if (page == 1) {
                ThreadPageMetadata(tid.toString(), NmbxdUrls.threadWebUrl(tid), thread.displayTitle() ?: summary.title)
            } else {
                null
            },
        )
    }

    override suspend fun getWebUrl(summary: ThreadSummary): String? =
        summary.id.toLongOrNull()?.takeIf { it > 0 }?.let(NmbxdUrls::threadWebUrl)

    /** Reads a forum that requires a 饼干, rather than trusting cookie presence. */
    override suspend fun validateSession(): Boolean = try {
        api.forumPage(SESSION_PROBE_FID, 1).isNotEmpty()
    } catch (_: AuthenticationRequiredException) {
        false
    }

    private suspend fun fetchFeed(board: Board, page: Int): List<NmbPost> {
        require(page > 0) { "X岛 page must be 1-based: $page" }
        return withAuthenticationExpiry {
            when (val ref = NmbxdBoards.parseBoardUrl(board.url) ?: throw IOException("Unknown X岛 board: ${board.url}")) {
                is NmbBoardRef.Forum -> api.forumPage(ref.fid, page)
                is NmbBoardRef.Timeline -> api.timelinePage(ref.id, page)
            }
        }
    }

    private suspend fun loadCatalog(refresh: Boolean): Catalog = catalogMutex.withLock {
        catalog?.takeUnless { refresh }?.let { return it }
        val (groups, timelines) = coroutineScope {
            val groups = async { withAuthenticationExpiry { api.forumGroups() } }
            val timelines = async { withAuthenticationExpiry { api.timelines() } }
            groups.await() to timelines.await()
        }
        Catalog(
            categories = NmbxdBoards.categories(groups),
            entries = NmbxdBoards.catalog(id, groups, timelines),
            timelineMaxPages = timelines.associate { it.id to it.maxPage },
        ).also { catalog = it }
    }

    /** Fills previews for quoted posts that are not on this page, so the reader sees what is answered. */
    private suspend fun withReplyPreviews(posts: List<Post>): List<Post> {
        val onPage = posts.map { it.id }.toSet()
        val missing = posts.asSequence()
            .flatMap { it.content.asSequence() }
            .filterIsInstance<Paragraph.ReplyTo>()
            .map { it.targetId }
            .filter { it !in onPage }
            .mapNotNull(String::toLongOrNull)
            .distinct()
            .take(MAX_REF_LOOKUPS_PER_PAGE)
            .toList()
        if (missing.isEmpty()) return posts
        val slots = Semaphore(MAX_CONCURRENT_REF_LOOKUPS)
        val previews = coroutineScope {
            missing.map { refId -> async { refId to slots.withPermit { refPreview(refId) } } }.awaitAll().toMap()
        }
        return posts.map { post ->
            post.copy(
                content = post.content.map { paragraph ->
                    if (paragraph is Paragraph.ReplyTo && paragraph.preview == null) {
                        paragraph.copy(preview = paragraph.targetId.toLongOrNull()?.let(previews::get))
                    } else {
                        paragraph
                    }
                },
            )
        }
    }

    private suspend fun refPreview(refId: Long): String? {
        synchronized(refPreviews) { if (refPreviews.containsKey(refId)) return refPreviews[refId] }
        val preview = try {
            api.ref(refId).content?.let(NmbxdContentParser::parse)
                ?.firstNotNullOfOrNull { (it as? Paragraph.Text)?.content }
        } catch (_: IOException) {
            return null
        } catch (_: AuthenticationRequiredException) {
            return null
        }
        synchronized(refPreviews) {
            refPreviews[refId] = preview
            while (refPreviews.size > REF_CACHE_SIZE) refPreviews.remove(refPreviews.keys.first())
        }
        return preview
    }

    private fun NmbPost.toSummary(boardUrl: String) = ThreadSummary(
        sourceId = this@NmbxdSource.id,
        boardUrl = boardUrl,
        id = id.toString(),
        title = displayTitle(),
        author = userHash,
        createdAt = NmbxdContentParser.parseTime(now),
        commentCount = replyCount,
        rawImage = imageUrl(),
        thumbnail = thumbUrl(),
        previewContent = NmbxdContentParser.parse(content.orEmpty()),
        sourceIconUrl = iconUrl,
        replyCount = replyCount,
    )

    private fun NmbPost.toPost() = Post(
        id = id.toString(),
        author = userHash,
        createdAt = NmbxdContentParser.parseTime(now),
        thumbnail = thumbUrl(),
        content = NmbxdContentParser.parse(content.orEmpty()) +
            listOfNotNull(imageUrl()?.let { Paragraph.ImageInfo(thumb = thumbUrl(), raw = it) }),
        comments = emptyList(),
        sourceIconUrl = iconUrl,
        replyCount = replyCount,
    )

    private fun NmbPost.displayTitle(): String? = title?.trim()?.takeIf { it.isNotEmpty() && it != UNTITLED }
    private fun NmbPost.imageUrl(): String? = img?.takeIf(String::isNotBlank)?.let { NmbxdUrls.imageUrl(it, ext.orEmpty()) }
    private fun NmbPost.thumbUrl(): String? = img?.takeIf(String::isNotBlank)?.let { NmbxdUrls.thumbUrl(it, ext.orEmpty()) }

    private fun decodeFeedToken(token: String): Pair<Int, Long?> {
        val parts = token.split(':')
        val page = parts.getOrNull(0)?.toIntOrNull()?.takeIf { it > 1 }
        val previous = parts.getOrNull(1)?.toLongOrNull()
        require(parts.size == 2 && page != null && previous != null) { "Invalid X岛 feed page token" }
        return page to previous
    }

    private suspend fun <T> withAuthenticationExpiry(block: suspend () -> T): T = try {
        block()
    } catch (error: AuthenticationRequiredException) {
        authenticationSession?.markExpired()
        throw error
    }

    private class Catalog(
        val categories: List<BoardCategory>,
        val entries: List<NmbCatalogEntry>,
        val timelineMaxPages: Map<Int, Int>,
    )

    private companion object {
        const val SOURCE_ID = "com.twkevinzhang.newshub.extension.nmbxd"
        const val TIPS_POST_ID = 9999999L
        const val UNTITLED = "无标题"
        const val SESSION_PROBE_FID = 89
        const val MAX_REF_LOOKUPS_PER_PAGE = 10
        const val MAX_CONCURRENT_REF_LOOKUPS = 4
        const val REF_CACHE_SIZE = 200
    }
}
