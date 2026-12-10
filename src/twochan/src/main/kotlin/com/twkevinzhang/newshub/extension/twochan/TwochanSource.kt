package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.extension_api.SessionAwareSource
import com.twkevinzhang.extension_api.SourceRuntime
import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.extension_api.model.BoardCatalogCoverage
import com.twkevinzhang.extension_api.model.BoardPage
import com.twkevinzhang.extension_api.model.BoardPageRequest
import com.twkevinzhang.extension_api.model.ThreadFeedFilter
import com.twkevinzhang.extension_api.model.ThreadFeedFilterOption
import com.twkevinzhang.extension_api.model.ThreadSummaryPage
import com.twkevinzhang.extension_api.model.ThreadSummaryPageRequest
import com.twkevinzhang.newshub.extension.runtime.SourceSiteUnavailableException
import com.twkevinzhang.extension_api.model.Thread
import com.twkevinzhang.extension_api.model.ThreadSummary
import com.twkevinzhang.newshub.extension.runtime.BoardCatalogPaging
import com.twkevinzhang.newshub.extension.runtime.BoardCatalogSnapshotCache
import com.twkevinzhang.newshub.extension.runtime.CatalogSnapshot
import com.twkevinzhang.newshub.extension.runtime.brokerBackedHttpClient
import com.twkevinzhang.newshub.extension.runtime.requireSourceSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.nodes.Document

private const val MENU_URL = "https://www.2chan.net/bbsmenu.html"
private const val SORT_CATALOG = "catalog"

private val SORT_FILTER = ThreadFeedFilter(
    id = "sort",
    name = "排序",
    options = listOf(ThreadFeedFilterOption("normal", "通常"), ThreadFeedFilterOption(SORT_CATALOG, "カタログ")),
    defaultOptionId = "normal",
)

class TwochanSource : SessionAwareSource {
    private lateinit var client: OkHttpClient
    private val boardCache = BoardCatalogSnapshotCache<List<Board>>()

    override val id = "com.twkevinzhang.newshub.extension.twochan"
    override val name = "2chan"
    override val language = "ja"
    override val version = 1
    override val iconUrl: String = "https://www.2chan.net/favicon.ico"
    override val defaultTimelineImage = ImageQuality.THUMBNAIL
    override val defaultDetailImage = ImageQuality.THUMBNAIL
    override val needsLogin = false

    override fun onAttach(runtime: SourceRuntime) {
        client = runtime.brokerBackedHttpClient()
    }

    override suspend fun getBoardPage(request: BoardPageRequest): BoardPage {
        require(request.query.categoryId == null) { "2chan has no board categories" }
        val snapshot = boardCache.get(request.contextEpoch, request.refresh) {
            val boards = BoardMenuParser.parse(fetch(MENU_URL), id)
            // Content-derived: continuation tokens stay valid when the menu is reloaded unchanged.
            CatalogSnapshot(
                value = boards,
                version = boards.joinToString("\n", transform = Board::url).hashCode().toString(),
                updatedAtMillis = System.currentTimeMillis(),
                coverage = BoardCatalogCoverage.AVAILABLE,
            )
        }
        val query = request.query.text.trim()
        val matches = snapshot.value.filter {
            query.isEmpty() || it.name.contains(query, ignoreCase = true) ||
                it.description.orEmpty().contains(query, ignoreCase = true)
        }
        return BoardCatalogPaging.page(matches, request, snapshot)
    }

    override suspend fun getThreadFeedFilters(board: Board): List<ThreadFeedFilter> = listOf(SORT_FILTER)

    override suspend fun getThreadSummaries(board: Board, page: Int): List<ThreadSummary> {
        val url = board.url + if (page <= 1) "futaba.htm" else "${page - 1}.htm"
        val document = try {
            fetch(url)
        } catch (error: SourceSiteUnavailableException) {
            // The site answers 404 one page past the last one.
            if (page > 1 && error.statusCode == 404) return emptyList()
            throw error
        }
        return ThreadListParser.parseIndex(document, board, id)
    }

    override suspend fun getThreadSummaryPage(request: ThreadSummaryPageRequest): ThreadSummaryPage {
        require(request.filters.keys.all { it == SORT_FILTER.id }) { "Unknown 2chan filter" }
        val sort = request.filters[SORT_FILTER.id] ?: SORT_FILTER.defaultOptionId
        require(SORT_FILTER.options.any { it.id == sort }) { "Unknown 2chan sort" }
        if (sort == SORT_CATALOG) {
            require(request.pageToken == null) { "2chan catalog has a single page" }
            val document = fetch(request.board.url + "futaba.php?mode=cat")
            return ThreadSummaryPage(ThreadListParser.parseCatalog(document, request.board, id))
        }
        val page = request.pageToken?.let {
            requireNotNull(it.toIntOrNull()?.takeIf { number -> number > 1 }) { "Invalid 2chan page token" }
        } ?: 1
        val summaries = getThreadSummaries(request.board, page)
        return ThreadSummaryPage(summaries, if (summaries.isEmpty()) null else (page + 1).toString())
    }

    override suspend fun getThread(summary: ThreadSummary): Thread {
        val url = threadUrl(summary)
        val posts = QuoteResolver.resolve(ThreadParser.parse(fetch(url)))
        return Thread(id = summary.id, url = url, title = summary.title, posts = posts)
    }

    override suspend fun getWebUrl(summary: ThreadSummary): String = threadUrl(summary)

    private fun threadUrl(summary: ThreadSummary) = "${summary.boardUrl}res/${summary.id}.htm"

    private suspend fun fetch(url: String): Document = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).build()).execute().requireSourceSuccess().use {
            parseFutaba(requireNotNull(it.body).bytes(), url)
        }
    }
}
