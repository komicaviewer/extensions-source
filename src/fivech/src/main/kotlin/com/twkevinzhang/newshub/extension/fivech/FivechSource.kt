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
        // https://{host}/test/read.cgi/{board}/{key}/
        val uri = URI(url)
        val segments = uri.path.split('/').filter { it.isNotEmpty() }
        require(segments.size >= 4 && segments[1] == "read.cgi") { "Not a 5ch thread address" }
        val (boardName, key) = segments[2] to segments[3]
        val base = "https://${uri.host}/$boardName"
        val dat = try {
            fetch("$base/dat/$key.dat")
        } catch (error: SourceSiteUnavailableException) {
            if (error.statusCode != 404) throw error
            // Threads that have dropped off the board move to the archive.
            fetch("$base/oyster/${key.take(4)}/$key.dat")
        }
        val thread = DatParser.parse(dat)
        return Thread(id = summary.id, url = url, title = thread.title ?: summary.title, posts = thread.posts)
    }

    override suspend fun getBoardWebUrl(board: Board): String = currentDomain(board.url)

    override suspend fun getWebUrl(summary: ThreadSummary): String = currentDomain(summary.id)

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
