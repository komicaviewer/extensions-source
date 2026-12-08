package com.twkevinzhang.newshub.extension.gamer

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import com.twkevinzhang.extension_api.AuthSpec
import com.twkevinzhang.extension_api.AuthenticatedSource
import com.twkevinzhang.extension_api.AuthenticationRequiredException
import com.twkevinzhang.extension_api.AuthenticationSession
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.extension_api.SourceRuntime
import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.extension_api.model.BoardCategory
import com.twkevinzhang.extension_api.model.BoardPage
import com.twkevinzhang.extension_api.model.BoardPageRequest
import com.twkevinzhang.extension_api.model.Comment
import com.twkevinzhang.extension_api.model.CommentContinuation
import com.twkevinzhang.extension_api.model.CommentPage
import com.twkevinzhang.extension_api.model.CommentSide
import com.twkevinzhang.extension_api.model.Paragraph
import com.twkevinzhang.extension_api.model.Post
import com.twkevinzhang.extension_api.model.Thread
import com.twkevinzhang.extension_api.model.ThreadPage
import com.twkevinzhang.extension_api.model.ThreadPageMetadata
import com.twkevinzhang.extension_api.model.ThreadSummary
import com.twkevinzhang.gamer_api.GamerApi
import com.twkevinzhang.gamer_api.model.GComment
import com.twkevinzhang.gamer_api.model.GPost
import com.twkevinzhang.gamer_api.parser.HOT_COMMENT_TYPE
import com.twkevinzhang.gamer_api.model.GImageInfo
import com.twkevinzhang.gamer_api.model.GLink
import com.twkevinzhang.gamer_api.model.GParagraph
import com.twkevinzhang.gamer_api.model.GQuote
import com.twkevinzhang.gamer_api.model.GReplyTo
import com.twkevinzhang.gamer_api.model.GRichText
import com.twkevinzhang.gamer_api.model.GText
import com.twkevinzhang.gamer_api.model.GTextColor
import com.twkevinzhang.gamer_api.model.GTextEmphasis
import com.twkevinzhang.gamer_api.model.GVideoInfo
import com.twkevinzhang.gamer_api.model.GVideoSite
import com.twkevinzhang.newshub.extension.runtime.brokerBackedHttpClient

class GamerSource : AuthenticatedSource {
    private lateinit var gamerApi: GamerApi
    private var authenticationSession: AuthenticationSession? = null

    override val id = "com.twkevinzhang.newshub.extension.gamer"
    override val name = "Gamer 巴哈姆特"
    override val language = "zh-TW"
    override val version = 13
    override val iconUrl: String = "https://i2.bahamut.com.tw/apple-touch-icon-72x72.png"
    override val defaultTimelineImage = ImageQuality.THUMBNAIL
    override val defaultDetailImage = ImageQuality.THUMBNAIL
    override val needsLogin = false
    override val authSpec = AuthSpec.WebCookie(
        loginUrl = "https://user.gamer.com.tw/login.php",
        allowedHosts = setOf(
            "user.gamer.com.tw",
            "forum.gamer.com.tw",
            "www.gamer.com.tw",
        ),
        cookieOrigins = setOf(
            "https://user.gamer.com.tw",
            "https://forum.gamer.com.tw",
        ),
        cookieDomains = setOf("gamer.com.tw"),
    )

    /** Uses the host's source-scoped client, so Gamer cookies cannot leak to another source. */
    override fun onAttach(runtime: SourceRuntime) {
        gamerApi = GamerApi(runtime.brokerBackedHttpClient())
        authenticationSession = runtime.authentication
    }

    override suspend fun getBoardCategories(): List<BoardCategory> = GAMER_CATEGORIES

    private val boardPager = GamerBoardPager(id)

    override suspend fun getBoardPage(request: BoardPageRequest): BoardPage {
        val query = request.query.text.trim()
        if (query.isNotEmpty() && request.query.categoryId != null) {
            throw UnsupportedOperationException("Gamer remote search does not support a category filter")
        }
        val category = request.query.categoryId?.let {
            requireNotNull(GAMER_CATEGORY_CODES[it]) { "Unknown Gamer board category" }
        } ?: ALL_BOARDS_CATEGORY_CODE
        return boardPager.page(request, if (query.isBlank()) BOARD_API_PAGE_SIZE else SEARCH_API_PAGE_SIZE) { page ->
            gamerApi.getBoardDirectoryPage(category, query, page)
        }
    }

    override suspend fun getThreadSummaries(board: Board, page: Int): List<ThreadSummary> = withAuthenticationExpiry {
        val req = gamerApi.getRequestBuilder()
            .setUrl(board.url.toHttpUrl())
            .setPage(page.takeIf { it != 0 })
            .build()
        gamerApi.getThreadSummaries(req).map { gNews ->
            ThreadSummary(
                sourceId = id,
                boardUrl = board.url,
                id = gNews.url,
                title = gNews.title,
                author = gNews.posterName,
                createdAt = null,
                commentCount = gNews.interactions,
                thumbnail = gNews.thumb,
                rawImage = gNews.thumb,
                previewContent = listOf(Paragraph.Text(gNews.preview)),
                sourceIconUrl = iconUrl,
                replyCount = gNews.interactions.takeIf { it > 0 },
            )
        }
    }

    override suspend fun getThread(summary: ThreadSummary): Thread = withAuthenticationExpiry {
        val req = gamerApi.getRequestBuilder()
            .setUrl(summary.id.toHttpUrl())
            .setPage(1)
            .build()
        val gPosts = gamerApi.getThread(req)
        Thread(
            id = summary.id,
            url = getWebUrl(summary),
            title = summary.title,
            posts = gPosts.map { gPost ->
                Post(
                    id = gPost.id,
                    author = gPost.posterName,
                    createdAt = gPost.createdAt,
                    thumbnail = gPost.content.filterIsInstance<GImageInfo>().firstOrNull()?.thumb,
                    content = gPost.content.map { it.toParagraph() },
                    comments = inlineComments(gPost),
                    commentContinuations = olderCommentsContinuation(gPost),
                    rawHtml = gPost.rawHtml,
                    sourceIconUrl = iconUrl,
                    replyCount = null,
                )
            },
        )
    }

    override suspend fun getThreadPage(summary: ThreadSummary, pageToken: String?): ThreadPage {
        if (pageToken != null) {
            throw UnsupportedOperationException("Gamer threads do not support post pagination")
        }
        val thread = getThread(summary)
        return ThreadPage(
            posts = thread.posts,
            nextPageToken = null,
            metadata = ThreadPageMetadata(
                id = thread.id,
                url = thread.url,
                title = thread.title,
            ),
        )
    }

    /** Loads the comments the thread page omitted, one moreCommend page at a time, going back in time. */
    override suspend fun getCommentContinuation(post: Post, continuation: CommentContinuation): CommentPage =
        withAuthenticationExpiry {
            val cursor = GamerCommentCursor.parse(continuation.token)
            val loadedIds = post.comments.mapTo(mutableSetOf(), Comment::id)
            val page = gamerApi.getCommentPage(
                gamerApi.getRequestBuilder().setUrl(cursor.url()).build(),
            )
            val nickBySn = post.comments.associate { it.id to it.author.orEmpty() } +
                page.comments.associate { it.sn to it.nick }
            // moreCommend lists newest first; return them oldest first, in display order.
            val comments = page.comments.map { it.toComment(nickBySn) }.filterNot { it.id in loadedIds }.asReversed()
            CommentPage(
                comments = comments,
                continuations = listOfNotNull(
                    page.nextSnC.takeIf { it > 0 }?.let {
                        CommentContinuation(cursor.copy(nextSnC = it).token(), side = CommentSide.BEFORE)
                    },
                ),
            )
        }

    /** Checks a protected board instead of treating the presence of a cookie as proof of login. */
    override suspend fun validateSession(): Boolean {
        val protectedBoard = Board(
            sourceId = id,
            url = "https://forum.gamer.com.tw/B.php?bsn=60076",
            name = "場外討論區",
        )
        return try {
            // A valid session must be able to parse at least one thread from this
            // active protected board. An empty result is not enough evidence of a
            // valid session, while ordinary empty boards remain valid elsewhere.
            getThreadSummaries(protectedBoard, page = 0).isNotEmpty()
        } catch (_: AuthenticationRequiredException) {
            false
        }
    }

    override suspend fun getWebUrl(summary: ThreadSummary): String = summary.id

    private suspend fun <T> withAuthenticationExpiry(block: suspend () -> T): T = try {
        block()
    } catch (error: AuthenticationRequiredException) {
        authenticationSession?.markExpired()
        throw error
    }
}

private const val ALL_BOARDS_CATEGORY_CODE = 21
private const val BOARD_API_PAGE_SIZE = 30
private const val SEARCH_API_PAGE_SIZE = 20

private val GAMER_CATEGORY_CODES = mapOf(
    "mobile" to 94,
    "pc" to 500,
    "console" to 52,
    "anime" to 22,
    "lifestyle" to 100,
    "site" to 28,
)

private val GAMER_CATEGORIES = listOf(
    BoardCategory("mobile", "手機"),
    BoardCategory("pc", "PC"),
    BoardCategory("console", "TV／掌機"),
    BoardCategory("anime", "動漫畫"),
    BoardCategory("lifestyle", "宅生活"),
    BoardCategory("site", "站務"),
)

private fun GParagraph.toParagraph(): com.twkevinzhang.extension_api.model.Paragraph = when (this) {
    is GQuote   -> com.twkevinzhang.extension_api.model.Paragraph.Quote(content)
    is GReplyTo -> com.twkevinzhang.extension_api.model.Paragraph.ReplyTo(targetId = content)
    is GText    -> com.twkevinzhang.extension_api.model.Paragraph.Text(content)
    is GRichText -> com.twkevinzhang.extension_api.model.Paragraph.RichText(
        runs = runs.map { run ->
            com.twkevinzhang.extension_api.model.RichTextRun(
                text = run.text,
                color = when (run.color) {
                    GTextColor.DEFAULT -> com.twkevinzhang.extension_api.model.RichTextColor.DEFAULT
                    GTextColor.BLACK -> com.twkevinzhang.extension_api.model.RichTextColor.BLACK
                    GTextColor.RED -> com.twkevinzhang.extension_api.model.RichTextColor.RED
                    GTextColor.GREEN -> com.twkevinzhang.extension_api.model.RichTextColor.GREEN
                    GTextColor.YELLOW -> com.twkevinzhang.extension_api.model.RichTextColor.YELLOW
                    GTextColor.BLUE -> com.twkevinzhang.extension_api.model.RichTextColor.BLUE
                    GTextColor.MAGENTA -> com.twkevinzhang.extension_api.model.RichTextColor.MAGENTA
                    GTextColor.CYAN -> com.twkevinzhang.extension_api.model.RichTextColor.CYAN
                    GTextColor.WHITE -> com.twkevinzhang.extension_api.model.RichTextColor.WHITE
                },
                emphasis = when (run.emphasis) {
                    GTextEmphasis.NORMAL -> com.twkevinzhang.extension_api.model.RichTextEmphasis.NORMAL
                    GTextEmphasis.BRIGHT -> com.twkevinzhang.extension_api.model.RichTextEmphasis.BRIGHT
                },
                linkUrl = run.linkUrl,
            )
        },
        layout = com.twkevinzhang.extension_api.model.RichTextLayout.PROSE,
    )
    is GImageInfo -> com.twkevinzhang.extension_api.model.Paragraph.ImageInfo(thumb, raw)
    is GLink    -> com.twkevinzhang.extension_api.model.Paragraph.Link(content)
    is GVideoInfo -> com.twkevinzhang.extension_api.model.Paragraph.VideoInfo(
        url = url,
        site = when (site) {
            GVideoSite.YOUTUBE -> com.twkevinzhang.extension_api.model.Paragraph.VideoInfo.Site.YOUTUBE
            GVideoSite.OTHER   -> com.twkevinzhang.extension_api.model.Paragraph.VideoInfo.Site.OTHER
        }
    )
    else        -> throw IllegalArgumentException("Unknown GParagraph: $this")
}

/**
 * Hot comments are older ones repeated on top; drop them while the full list can still load them in
 * order. The page lists the rest newest first; return them oldest first, in display order.
 */
private fun inlineComments(gPost: GPost): List<Comment> {
    val nickBySn = gPost.inlineComments.associate { it.sn to it.nick }
    return gPost.inlineComments
        .filter { gPost.comments <= 0 || it.type != HOT_COMMENT_TYPE }
        .map { it.toComment(nickBySn) }
        .asReversed()
}

private fun olderCommentsContinuation(gPost: GPost): List<CommentContinuation>? {
    if (gPost.comments <= 0 || gPost.bsn.isBlank()) return null
    val cursor = GamerCommentCursor(bsn = gPost.bsn, snB = gPost.id, nextSnC = 0)
    return listOf(CommentContinuation(cursor.token(), remainingCount = gPost.comments, side = CommentSide.BEFORE))
}

private fun GComment.toComment(nickBySn: Map<String, String>) = Comment(
    id = sn,
    author = nick,
    createdAt = parseGamerTime(wtime),
    content = commentParagraphs(content, nickBySn),
)

private val GAMER_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Taipei")

internal fun parseGamerTime(value: String): Long? = try {
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).apply {
        timeZone = GAMER_TIME_ZONE
        isLenient = false
    }.parse(value)?.time
} catch (_: ParseException) {
    null
}

/** Host-opaque comment cursor; only digits travel through it, so the URL cannot be redirected. */
internal data class GamerCommentCursor(val bsn: String, val snB: String, val nextSnC: Long) {
    fun token(): String = "$bsn:$snB:$nextSnC"

    fun url(): HttpUrl = HttpUrl.Builder()
        .scheme("https")
        .host("forum.gamer.com.tw")
        .addPathSegments("ajax/moreCommend.php")
        .addQueryParameter("bsn", bsn)
        .addQueryParameter("snB", snB)
        .apply { if (nextSnC > 0) addQueryParameter("next_snC", nextSnC.toString()) }
        .build()

    companion object {
        private val TOKEN = Regex("""^(\d{1,12}):(\d{1,15}):(\d{1,18})$""")

        fun parse(token: String): GamerCommentCursor {
            val match = requireNotNull(TOKEN.matchEntire(token)) { "Invalid Gamer comment cursor" }
            val (bsn, snB, next) = match.destructured
            return GamerCommentCursor(bsn, snB, next.toLong())
        }
    }
}
