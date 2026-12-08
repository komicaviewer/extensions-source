package com.twkevinzhang.newshub.extension.gamer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import com.twkevinzhang.extension_api.AuthState
import com.twkevinzhang.extension_api.AuthenticationSession
import com.twkevinzhang.extension_api.SourceRuntime
import com.twkevinzhang.extension_api.model.Comment
import com.twkevinzhang.extension_api.model.CommentContinuation
import com.twkevinzhang.extension_api.model.CommentSide
import com.twkevinzhang.extension_api.model.ThreadSummary
import com.twkevinzhang.newshub.extension.runtime.asTestSourceNetwork

class GamerSourceCommentTest {

    @Test
    fun `thread shows embedded comments oldest first and offers older ones above`() = runTest {
        val urls = mutableListOf<String>()
        val source = source { chain ->
            urls += chain.request().url.toString()
            response(chain, THREAD_HTML)
        }

        val post = source.getThread(SUMMARY).posts.single()

        assertEquals(1, urls.size)
        assertEquals(listOf("302", "303"), post.comments.map(Comment::id))
        assertEquals("最新留言", (post.comments.last().content.single() as com.twkevinzhang.extension_api.model.Paragraph.Text).content)
        assertEquals("小明", post.comments.last().author)
        assertEquals(1_764_946_800_000L, post.comments.last().createdAt)
        val continuation = post.commentContinuations.orEmpty().single()
        assertEquals(115, continuation.remainingCount)
        assertEquals(null, continuation.parentId)
        assertEquals(null, continuation.anchorCommentId)
        assertEquals(CommentSide.BEFORE, continuation.side)
    }

    @Test
    fun `continuation loads older comments page by page and skips ones already shown`() = runTest {
        val urls = mutableListOf<okhttp3.HttpUrl>()
        val source = source { chain ->
            val url = chain.request().url
            urls += url
            when {
                url.encodedPath.endsWith("/C.php") -> response(chain, THREAD_HTML)
                url.queryParameter("next_snC") == null -> response(chain, commentJson(listOf("303", "300"), nextSnC = 299))
                else -> response(chain, commentJson(listOf("299", "1"), nextSnC = 0))
            }
        }
        val post = source.getThread(SUMMARY).posts.single()

        val first = source.getCommentContinuation(post, post.commentContinuations.orEmpty().single())
        assertEquals(listOf("300"), first.comments.map(Comment::id))
        assertEquals("forum.gamer.com.tw", urls.last().host)
        assertEquals("/ajax/moreCommend.php", urls.last().encodedPath)
        assertEquals("1", urls.last().queryParameter("bsn"))
        assertEquals("123", urls.last().queryParameter("snB"))

        assertEquals(CommentSide.BEFORE, first.continuations.single().side)
        val second = source.getCommentContinuation(post, first.continuations.single())
        assertEquals("299", urls.last().queryParameter("next_snC"))
        assertEquals(listOf("1", "299"), second.comments.map(Comment::id))
        assertTrue(second.continuations.isEmpty())
    }

    @Test
    fun `forged continuation token is rejected before any request`() = runTest {
        var requests = 0
        val source = source { chain ->
            requests++
            response(chain, "{}")
        }
        val post = com.twkevinzhang.extension_api.model.Post("123", null, null, null, emptyList(), emptyList())

        listOf("1:123:0/../x", "https://evil.example/:1:0", "1:123", "").forEach { token ->
            try {
                source.getCommentContinuation(post, CommentContinuation(token.ifEmpty { " x" }))
                fail("Expected $token to be rejected")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
        }
        assertEquals(0, requests)
    }

    private fun commentJson(ids: List<String>, nextSnC: Long): String = buildString {
        append("{")
        ids.forEachIndexed { index, id ->
            append("\"$index\":{\"bsn\":1,\"sn\":$id,\"userid\":\"u$id\",\"comment\":\"\",\"gp\":\"0\",")
            append("\"bp\":\"0\",\"wtime\":\"2025-12-05 23:00:00\",\"mtime\":\"\",\"delreason\":\"\",\"state\":\"\",")
            append("\"floor\":1,\"type\":\"\",\"content\":\"c$id\",\"snB\":\"123\",\"time\":\"\",\"nick\":\"n$id\"},")
        }
        append("\"next_snC\":$nextSnC}")
    }

    private fun source(interceptor: (Interceptor.Chain) -> Response): GamerSource {
        val client = OkHttpClient.Builder().addInterceptor(Interceptor(interceptor)).build()
        return GamerSource().apply {
            onAttach(object : SourceRuntime {
                override val network = client.asTestSourceNetwork()
                override val authentication = object : AuthenticationSession {
                    override val state = MutableStateFlow(AuthState.SignedIn)
                    override fun markExpired() = Unit
                }
            })
        }
    }

    private fun response(chain: Interceptor.Chain, body: String): Response = Response.Builder()
        .request(chain.request())
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("OK")
        .body(body.toResponseBody("text/html".toMediaType()))
        .build()

    private companion object {
        val SUMMARY = ThreadSummary(
            sourceId = "com.twkevinzhang.newshub.extension.gamer",
            boardUrl = "https://forum.gamer.com.tw/B.php?bsn=1",
            id = "https://forum.gamer.com.tw/C.php?bsn=1&snA=2",
            title = "Thread title",
            author = "Summary author",
            createdAt = null,
            commentCount = null,
            rawImage = null,
            thumbnail = null,
            previewContent = emptyList(),
        )

        fun comment(sn: String, nick: String, time: String, text: String, hot: Boolean = false) = """
            <div class="c-reply__item" id="Commendcontent_$sn">
              <a class="reply-content__user" href="//home.gamer.com.tw/u$sn">$nick</a>
              <article class="reply-content__article">${if (hot) "<span class=\"comment_hot-tag\">HOT</span>" else ""}<span class="comment_content">$text</span></article>
              <div class="edittime" name="comment_floor">B$sn</div>
              <div class="edittime" data-tippy-content="留言時間 $time"> $time</div>
            </div>
        """

        val THREAD_HTML = """
            <section class="c-section" id="post_123">
              <div class="c-post__header">
                <h1 class="c-post__header__title">Parsed title</h1>
                <div class="c-post__header__info">
                  <a class="edittime tippy-post-info" data-mtime="2026-07-26 12:00:00"></a>
                </div>
              </div>
              <a class="username">Author</a>
              <a class="userid">author-id</a>
              <div class="gp"><a class="count tippy-gpbp-list">0</a></div>
              <div class="bp"><a class="count tippy-gpbp-list">0</a></div>
              <div class="c-article__content">Thread body</div>
              <div class="c-post__footer c-reply">
                <a id="showoldCommend_123" class="more-reply"><span>還有 115 則留言</span></a>
                <div id="Commendlist_123">
                  ${comment("1", "老王", "2021-03-11 16:43:45", "熱門舊留言", hot = true)}
                  ${comment("302", "小華", "2025-12-05 22:00:00", "較早留言")}
                  ${comment("303", "小明", "2025-12-05 23:00:00", "最新留言")}
                </div>
              </div>
            </section>
        """.trimIndent()
    }
}
