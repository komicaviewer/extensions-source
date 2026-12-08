package com.twkevinzhang.newshub.extension.nmbxd

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import com.twkevinzhang.extension_api.AuthSpec
import com.twkevinzhang.extension_api.AuthState
import com.twkevinzhang.extension_api.AuthenticationRequiredException
import com.twkevinzhang.extension_api.AuthenticationSession
import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.extension_api.model.BoardCatalogMode
import com.twkevinzhang.extension_api.model.BoardPageRequest
import com.twkevinzhang.extension_api.model.BoardQuery
import com.twkevinzhang.extension_api.model.Paragraph
import com.twkevinzhang.extension_api.model.ThreadSummary
import com.twkevinzhang.extension_api.model.ThreadSummaryPageRequest

class NmbxdSourceTest {
    private val server = MockWebServer()
    private val routes = mutableMapOf<String, String>()
    private val authentication = FakeAuthenticationSession()

    init {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                routes[request.path]?.let { MockResponse().setBody(it) } ?: MockResponse().setResponseCode(404)
        }
        server.start()
        routes["/Api/getForumList"] = fixture("forums.json")
        routes["/Api/getTimelineList"] = fixture("tl.json")
    }

    private val source = NmbxdSource(NmbxdApi(OkHttpClient(), server.url("/")), authentication)

    @After fun tearDown() = server.shutdown()

    @Test fun `source declares X岛 web cookie authentication`() {
        val spec = NmbxdSource().authSpec as AuthSpec.WebCookie

        assertEquals("https://www.nmbxd1.com/Member/User/Index/login.html", spec.loginUrl)
        assertEquals(setOf("www.nmbxd1.com"), spec.allowedHosts)
        assertEquals(setOf("https://www.nmbxd1.com"), spec.cookieOrigins)
    }

    @Test fun `board search filters by name`() = runBlocking {
        val page = source.getBoardPage(BoardPageRequest(query = BoardQuery(text = "技术")))

        assertTrue(page.boards.any { it.name == "技术宅(代码)" })
        assertTrue(page.boards.all { "技术" in it.name || "技术" in it.description.orEmpty() })
        assertEquals(BoardCatalogMode.CATALOG, page.catalogInfo?.mode)
    }

    @Test fun `board category filter and paging`() = runBlocking {
        val first = source.getBoardPage(BoardPageRequest(query = BoardQuery(categoryId = "group:4"), pageSize = 10))
        val second = source.getBoardPage(
            BoardPageRequest(query = BoardQuery(categoryId = "group:4"), pageSize = 10, pageToken = first.nextPageToken),
        )

        assertEquals(10, first.boards.size)
        assertEquals(4, second.boards.size)
        assertNull(second.nextPageToken)
    }

    @Test fun `forum feed maps summaries`() = runBlocking {
        routes["/Api/showf?id=4&page=1"] = fixture("showf.json")

        val page = source.getThreadSummaryPage(ThreadSummaryPageRequest(forum(4)))
        val first = page.summaries.first()

        assertEquals(20, page.summaries.size)
        assertEquals("52752005", first.id)
        assertNull(first.title)
        assertEquals("Admin", first.author)
        assertEquals(1665933267000L, first.createdAt)
        assertEquals(7, first.commentCount)
        assertEquals("https://image.nmb.best/image/2022-12-04/638c87770b738.jpg", first.rawImage)
        assertEquals("https://image.nmb.best/thumb/2022-12-04/638c87770b738.jpg", first.thumbnail)
        assertNotNull(page.nextPageToken)
    }

    @Test fun `empty img yields no image`() = runBlocking {
        routes["/Api/showf?id=4&page=1"] =
            """[{"id":1,"fid":4,"ReplyCount":0,"img":"","ext":"","now":"2022-10-16(日)23:14:27","user_hash":"a","name":"无名氏","title":"标题","content":"hi","admin":0,"Replies":[]}]"""

        val summary = source.getThreadSummaryPage(ThreadSummaryPageRequest(forum(4))).summaries.single()

        assertNull(summary.rawImage)
        assertNull(summary.thumbnail)
        assertEquals("标题", summary.title)
        assertFalse(summary.previewContent.any { it is Paragraph.ImageInfo })
    }

    @Test fun `feed stops when page repeats previous first id`() = runBlocking {
        routes["/Api/showf?id=4&page=1"] = fixture("showf.json")
        routes["/Api/showf?id=4&page=2"] = fixture("showf.json")

        val first = source.getThreadSummaryPage(ThreadSummaryPageRequest(forum(4)))
        val second = source.getThreadSummaryPage(ThreadSummaryPageRequest(forum(4), pageToken = first.nextPageToken))

        assertTrue(second.summaries.isEmpty())
        assertNull(second.nextPageToken)
    }

    @Test fun `feed stops on empty page`() = runBlocking {
        routes["/Api/showf?id=4&page=1"] = "[]"

        val page = source.getThreadSummaryPage(ThreadSummaryPageRequest(forum(4)))

        assertTrue(page.summaries.isEmpty())
        assertNull(page.nextPageToken)
    }

    @Test fun `timeline feed stops at maxPage`() = runBlocking {
        routes["/Api/timeline?id=1&page=20"] = fixture("showf.json")
        val board = Board(SOURCE_ID, NmbxdUrls.timelineWebUrl(1), "综合线")

        val page = source.getThreadSummaryPage(ThreadSummaryPageRequest(board, pageToken = "20:1"))

        assertEquals(20, page.summaries.size)
        assertNull(page.nextPageToken)
    }

    @Test fun `thread first page has op then replies without tips`() = runBlocking {
        routes["/Api/thread?id=56578280&page=1"] = fixture("th1.json")

        val page = source.getThreadPage(summary(56578280), pageToken = null)

        assertEquals(20, page.posts.size)
        assertEquals("56578280", page.posts.first().id)
        assertFalse(page.posts.any { it.id == "9999999" })
        assertEquals("2", page.nextPageToken)
        assertEquals("https://www.nmbxd1.com/t/56578280", page.metadata?.url)
        assertTrue(page.posts.first().content.contains(
            Paragraph.ImageInfo(
                thumb = "https://image.nmb.best/thumb/2023-04-02/642952870c45c.jpg",
                raw = "https://image.nmb.best/image/2023-04-02/642952870c45c.jpg",
            ),
        ))
    }

    @Test fun `later thread page has replies only`() = runBlocking {
        routes["/Api/thread?id=56578280&page=2"] = fixture("th1.json")

        val page = source.getThreadPage(summary(56578280), pageToken = "2")

        assertEquals(19, page.posts.size)
        assertFalse(page.posts.any { it.id == "56578280" })
    }

    @Test fun `thread page with only tips ends pagination`() = runBlocking {
        routes["/Api/thread?id=56578280&page=9"] = fixture("th9.json")

        val page = source.getThreadPage(summary(56578280), pageToken = "9")

        assertTrue(page.posts.isEmpty())
        assertNull(page.nextPageToken)
    }

    @Test fun `out of page reply reference gets ref preview`() = runBlocking {
        routes["/Api/thread?id=56578280&page=2"] =
            """{"id":56578280,"fid":4,"ReplyCount":2,"img":"","ext":"","now":"2023-04-02(日)18:01:41","user_hash":"op","name":"无名氏","title":"无标题","content":"op","admin":0,"Replies":[{"id":2,"img":"","ext":"","now":"2023-04-02(日)18:01:41","user_hash":"b","name":"无名氏","title":"无标题","content":"&gt;&gt;No.52946889<br>同意","admin":0}]}"""
        routes["/Api/ref?id=52946889"] = fixture("ref.json")

        val reply = source.getThreadPage(summary(56578280), pageToken = "2").posts.single()

        val replyTo = reply.content.filterIsInstance<Paragraph.ReplyTo>().single()
        assertEquals("52946889", replyTo.targetId)
        assertEquals("常用串串号（持续更新）", replyTo.preview)
    }

    @Test fun `restricted board throws and marks session expired`() {
        routes["/Api/showf?id=98&page=1"] = fixture("danger.json")

        assertThrows(AuthenticationRequiredException::class.java) {
            runBlocking { source.getThreadSummaryPage(ThreadSummaryPageRequest(forum(98))) }
        }
        assertTrue(authentication.expired)
    }

    @Test fun `validateSession false when restricted board denied`() = runBlocking {
        routes["/Api/showf?id=89&page=1"] = fixture("danger.json")

        assertFalse(source.validateSession())
    }

    @Test fun `validateSession true when restricted board returns threads`() = runBlocking {
        routes["/Api/showf?id=89&page=1"] = fixture("showf.json")

        assertTrue(source.validateSession())
    }

    private fun forum(fid: Int) = Board(SOURCE_ID, NmbxdUrls.forumWebUrl(fid), "forum $fid")

    private fun summary(tid: Long) = ThreadSummary(
        sourceId = SOURCE_ID,
        boardUrl = NmbxdUrls.forumWebUrl(4),
        id = tid.toString(),
        title = null,
        author = null,
        createdAt = null,
        commentCount = null,
        rawImage = null,
        thumbnail = null,
        previewContent = emptyList(),
    )

    private class FakeAuthenticationSession : AuthenticationSession {
        override val state = MutableStateFlow(AuthState.Unknown)
        var expired = false
        override fun markExpired() {
            expired = true
        }
    }

    private companion object {
        const val SOURCE_ID = "com.twkevinzhang.newshub.extension.nmbxd"
    }
}
