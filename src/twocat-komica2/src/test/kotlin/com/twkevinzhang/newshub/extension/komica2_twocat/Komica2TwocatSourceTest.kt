package com.twkevinzhang.newshub.extension.twocat.komica2

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import com.twkevinzhang.extension_api.model.BoardPageRequest
import com.twkevinzhang.extension_api.model.BoardQuery
import com.twkevinzhang.extension_api.model.Paragraph
import com.twkevinzhang.extension_api.model.ThreadSummary
import com.twkevinzhang.newshub.extension.twocat.komica2.model.Komica2TwocatBoards
import com.twkevinzhang.newshub.extension.runtime.asTestSourceRuntime
import com.twkevinzhang.newshub.extension.runtime.SourceSiteUnavailableException
import com.twkevinzhang.newshub.extension.runtime.SourceSiteUnavailableReason

class Komica2TwocatSourceTest {
    private val board = Komica2TwocatBoards.all.first()

    @Test
    fun `source version is incremented and board catalog has no categories`() = runBlocking {
        val source = Komica2TwocatSource()

        assertEquals(11, source.version)
        assertEquals(emptyList<Any>(), source.getBoardCategories())
        assertEquals(Komica2TwocatBoards.all, source.getBoardPage(BoardPageRequest(pageSize = 50)).boards)
        assertEquals(listOf(board), source.getBoardPage(BoardPageRequest(BoardQuery(text = "東方"))).boards)
        assertEquals(emptyList<Any>(), source.getBoardPage(BoardPageRequest(BoardQuery(text = "不存在"))).boards)
        assertEquals(emptyList<Any>(), source.getBoardPage(BoardPageRequest(BoardQuery(categoryId = "anime"))).boards)
    }

    @Test
    fun `summary and thread HTTP errors are typed without leaking request URLs`() = runBlocking {
        val source = Komica2TwocatSource().apply { onAttach(notFoundClient().asTestSourceRuntime()) }
        val summary = ThreadSummary(
            sourceId = source.id,
            boardUrl = board.url,
            id = "${board.url}?res=42",
            title = null,
            author = null,
            createdAt = null,
            commentCount = null,
            rawImage = null,
            thumbnail = null,
            previewContent = emptyList(),
        )

        val summaryFailure = assertSiteUnavailable { source.getThreadSummaries(board, page = 1) }
        val threadFailure = assertSiteUnavailable { source.getThread(summary) }
        assertEquals(404, summaryFailure.statusCode)
        assertEquals(404, threadFailure.statusCode)
        assertEquals(SourceSiteUnavailableReason.HTTP_ERROR, summaryFailure.reason)
        assertEquals(SourceSiteUnavailableReason.HTTP_ERROR, threadFailure.reason)
        assertEquals(false, summaryFailure.message.orEmpty().contains("2cat.org"))
        assertEquals(false, threadFailure.message.orEmpty().contains("res=42"))
    }

    private val hanime = Komica2TwocatBoards.all.single { it.url == "https://2cat.org/~hanime/" }
    private val hiso = Komica2TwocatBoards.all.single { it.url == "https://2cat.org/hiso/pixmicat.php" }

    private fun hanimeFake() = FakeTwocat().apply {
        pages = { slug, url ->
            if (slug != "hanime") null
            else resource(if ("res=" in url) "hanime-thread.html" else "hanime-summaries.html")
        }
    }

    private fun resource(name: String): String =
        requireNotNull(javaClass.classLoader!!.getResource(name)) { name }.readText()

    @Test
    fun `gated board summaries use decoy and keep real-path ids`() = runBlocking {
        val fake = hanimeFake()
        val source = Komica2TwocatSource().apply { onAttach(fake.client.asTestSourceRuntime()) }

        val summaries = source.getThreadSummaries(hanime, page = 1)

        assertEquals(
            listOf("https://2cat.uk/hanime/?res=18734", "https://2cat.uk/hanime/?res=18733"),
            summaries.map { it.id },
        )
        assertEquals(setOf("https://2cat.org/~hanime/"), summaries.map { it.boardUrl }.toSet())
        assertEquals("https://2cat.uk/granblue/", fake.requests.last())
    }

    @Test
    fun `gated thread fetch rewrites stored id to current decoy`() = runBlocking {
        val fake = hanimeFake()
        val source = Komica2TwocatSource().apply { onAttach(fake.client.asTestSourceRuntime()) }
        val summary = source.getThreadSummaries(hanime, page = 1).first()
        fake.decoy = "/webgame2/"
        fake.expire()

        val thread = source.getThread(summary)

        assertEquals(listOf("18734", "18738"), thread.posts.map { it.id })
        assertEquals("https://2cat.uk/hanime/?res=18734", thread.id)
        assertEquals("https://2cat.uk/webgame2/?res=18734", fake.requests.last())
    }

    @Test
    fun `gated video plays its cached file even behind a cached 404 and keeps the thumbnail in summaries`() = runBlocking {
        val playable = "https://img.2cat.uk/gifura/src/1792014381821.mp4"
        val broken = "https://img.2cat.uk/gifura/src/1792014381822.mp4"
        val fake = FakeTwocat().apply {
            pages = { slug, _ -> if (slug == "gifura") gifuraPage(playable, broken) else null }
            viewers = mapOf(playable to resource("gifura-viewer.html"))
            cachedMisses = setOf(playable)
        }
        val source = Komica2TwocatSource().apply { onAttach(fake.client.asTestSourceRuntime()) }

        val summary = source.getThreadSummaries(gifura, page = 1).single()
        val post = source.getThread(summary).posts.single()

        val thumb = "https://img.2cat.uk/gifura/thumb/1792014381821s.jpg"
        assertEquals(thumb, summary.thumbnail)
        assertEquals(false, summary.previewContent.any { it is Paragraph.VideoInfo })
        assertEquals(thumb, post.thumbnail)
        assertEquals(
            listOf(
                Paragraph.VideoInfo("https://img.2cat.uk/cache/1792014381821.c279cbf53bcfbb87d32f85d60eae649c.mp4"),
                Paragraph.ImageInfo(
                    "https://img.2cat.uk/gifura/thumb/1792014381822s.jpg",
                    "https://img.2cat.uk/gifura/thumb/1792014381822s.jpg",
                ),
            ),
            post.content.filter { it is Paragraph.ImageInfo || it is Paragraph.VideoInfo },
        )
    }

    private val gifura = Komica2TwocatBoards.all.single { it.url == "https://2cat.org/~gifura/" }

    private fun gifuraPage(vararg videos: String) = """
        <html><head><title>短片裏 / GIF裏</title></head><body><div id="threads">
          <div class="threadpost" id="r49301">
            ${videos.joinToString("") { """<a href="#" title="${it.substringAfterLast('/')}" class="imglink"><img class="img"></a>""" }}
            <span class="title">Fixture</span> [26/10/15(四)05:46 ID:fixture]
            <a href="/gifura/?res=49301&amp;no=49301" class="report-btn">檢舉</a>
            <a href="javascript:quote(49301);" class="qlink">No.49301</a>
            <div class="quote">fixture</div>
          </div>
        </div></body></html>
    """.trimIndent()

    @Test
    fun `hiso board uses plain pixmicat request`() = runBlocking {
        val fake = FakeTwocat()
        val source = Komica2TwocatSource().apply { onAttach(fake.client.asTestSourceRuntime()) }

        assertSiteUnavailable { source.getThreadSummaries(hiso, page = 1) }

        assertEquals(listOf("https://2cat.org/hiso/pixmicat.php"), fake.requests)
    }

    @Test
    fun `summary reply count excludes the head post`() = runBlocking {
        val fake = hanimeFake()
        val source = Komica2TwocatSource().apply { onAttach(fake.client.asTestSourceRuntime()) }

        assertEquals(listOf(1, 3), source.getThreadSummaries(hanime, page = 1).map { it.commentCount })
    }

    @Test
    fun `gated thread url is the board entry`() = runBlocking {
        val fake = hanimeFake()
        val source = Komica2TwocatSource().apply { onAttach(fake.client.asTestSourceRuntime()) }
        val summary = source.getThreadSummaries(hanime, page = 1).first()

        assertEquals("https://2cat.org/~hanime/", source.getThread(summary).url)
    }

    @Test
    fun `web url for gated thread is board entry`() = runBlocking {
        val fake = hanimeFake()
        val source = Komica2TwocatSource().apply { onAttach(fake.client.asTestSourceRuntime()) }
        val summary = source.getThreadSummaries(hanime, page = 1).first()

        assertEquals("https://2cat.org/~hanime/", source.getWebUrl(summary))
    }

    private fun notFoundClient(): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            Response.Builder()
                .request(chain.request().newBuilder().url("https://2cat.uk/pixmicat.php/").build())
                .protocol(Protocol.HTTP_1_1)
                .code(404)
                .message("Not Found")
                .body("".toResponseBody())
                .build()
        }
        .build()

    private suspend fun assertSiteUnavailable(
        block: suspend () -> Unit,
    ): SourceSiteUnavailableException = try {
        block()
        throw AssertionError("Expected SourceSiteUnavailableException")
    } catch (exception: SourceSiteUnavailableException) {
        exception
    }
}
