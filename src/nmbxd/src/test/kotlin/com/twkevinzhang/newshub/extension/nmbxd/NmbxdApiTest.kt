package com.twkevinzhang.newshub.extension.nmbxd

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import com.twkevinzhang.extension_api.AuthenticationRequiredException
import java.io.IOException

class NmbxdApiTest {
    private lateinit var server: MockWebServer
    private lateinit var api: NmbxdApi

    @Before fun setUp() {
        server = MockWebServer().apply { start() }
        api = NmbxdApi(OkHttpClient(), server.url("/"))
    }

    @After fun tearDown() = server.shutdown()

    @Test fun `forumPage parses showf fixture`() = runBlocking {
        server.enqueue(MockResponse().setBody(fixture("showf.json")))

        val threads = api.forumPage(fid = 4, page = 1)

        assertEquals(20, threads.size)
        assertEquals(52752005L, threads[0].id)
        assertEquals(5, threads[0].replies.orEmpty().size)
        assertEquals(2, threads[0].remainReplies)
    }

    @Test fun `thread parses replies including tips`() = runBlocking {
        server.enqueue(MockResponse().setBody(fixture("th1.json")))

        val thread = api.thread(tid = 56578280L, page = 1)

        assertEquals(56578280L, thread.id)
        assertEquals(20, thread.replies.orEmpty().size)
        assertEquals(9999999L, thread.replies!![0].id)
    }

    @Test fun `login error throws AuthenticationRequiredException`() {
        server.enqueue(MockResponse().setBody(fixture("danger.json")))

        assertThrows(AuthenticationRequiredException::class.java) {
            runBlocking { api.forumPage(fid = 98, page = 1) }
        }
    }

    @Test fun `http 403 throws AuthenticationRequiredException`() {
        server.enqueue(MockResponse().setResponseCode(403))

        assertThrows(AuthenticationRequiredException::class.java) {
            runBlocking { api.forumPage(fid = 98, page = 1) }
        }
    }

    @Test fun `other success false throws IOException`() {
        server.enqueue(MockResponse().setBody("""{"success":false,"error":"该串不存在"}"""))

        val error = assertThrows(IOException::class.java) {
            runBlocking { api.thread(tid = 1L, page = 1) }
        }
        assertEquals("该串不存在", error.message)
    }

    @Test fun `requests hit Api path with query`() = runBlocking {
        server.enqueue(MockResponse().setBody("[]"))
        server.enqueue(MockResponse().setBody(fixture("th1.json")))
        server.enqueue(MockResponse().setBody("[]"))
        server.enqueue(MockResponse().setBody(fixture("ref.json")))

        api.forumPage(fid = 4, page = 2)
        api.thread(tid = 1L, page = 3)
        api.timelinePage(id = 1, page = 4)
        api.ref(id = 52946889L)

        assertEquals("/Api/showf?id=4&page=2", server.takeRequest().path)
        assertEquals("/Api/thread?id=1&page=3", server.takeRequest().path)
        assertEquals("/Api/timeline?id=1&page=4", server.takeRequest().path)
        assertEquals("/Api/ref?id=52946889", server.takeRequest().path)
    }

    @Test fun `catalog endpoints parse fixtures`() = runBlocking {
        server.enqueue(MockResponse().setBody(fixture("forums.json")))
        server.enqueue(MockResponse().setBody(fixture("tl.json")))

        val groups = api.forumGroups()
        val timelines = api.timelines()

        assertEquals(listOf("综合", "亚文化", "创作", "游戏", "生活", "管理"), groups.map { it.name })
        val diary = groups.flatMap { it.forums }.single { it.id == 89 }
        assertEquals(2, diary.permissionLevel)
        assertEquals(7, timelines.size)
        assertEquals(20, timelines[0].maxPage)
        assertEquals("/Api/getForumList", server.takeRequest().path)
        assertEquals("/Api/getTimelineList", server.takeRequest().path)
    }
}

internal fun fixture(name: String): String =
    checkNotNull(NmbxdApiTest::class.java.classLoader!!.getResource("nmbxd/$name")) { name }.readText()

class NmbxdApiStringErrorTest {
    @Test fun `json string body becomes readable IOException`() {
        val server = MockWebServer().apply { start() }
        server.enqueue(MockResponse().setBody("\"该串不存在\""))

        val error = assertThrows(IOException::class.java) {
            runBlocking { NmbxdApi(OkHttpClient(), server.url("/")).thread(tid = 1L, page = 1) }
        }
        server.shutdown()
        assertEquals("该串不存在", error.message)
    }
}
