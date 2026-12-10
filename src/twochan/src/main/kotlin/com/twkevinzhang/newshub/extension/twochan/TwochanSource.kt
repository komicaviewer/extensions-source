package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.extension_api.SessionAwareSource
import com.twkevinzhang.extension_api.SourceRuntime
import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.extension_api.model.BoardCatalogCoverage
import com.twkevinzhang.extension_api.model.BoardPage
import com.twkevinzhang.extension_api.model.BoardPageRequest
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

    override suspend fun getThreadSummaries(board: Board, page: Int): List<ThreadSummary> =
        TODO("task 2")

    override suspend fun getThread(summary: ThreadSummary): Thread = TODO("task 3")

    private suspend fun fetch(url: String): Document = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).build()).execute().requireSourceSuccess().use {
            parseFutaba(requireNotNull(it.body).bytes(), url)
        }
    }
}
