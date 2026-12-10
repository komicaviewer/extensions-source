package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.model.Paragraph
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private fun reply(no: Int, body: String, head: String = "", date: String = "26/12/10(木)18:13:44") =
    """<table><tr><td class="rts">…</td><td class="rtd">$head<span class="cnw">$date</span><span class="cno">No.$no</span><blockquote>$body</blockquote></td></tr></table>"""

fun threadPage(vararg replies: String) =
    """<div class="thre" data-res="1">画像ファイル名：<a href="/b/src/1.jpg">1.jpg</a><br><a href="/b/src/1.jpg"><img src='/b/thumb/1s.jpg'></a><span class="csb">無念</span>Name<span class="cnm">としあき</span><span class="cnw">26/12/10(木)18:13:44</span><span class="cno">No.1</span><blockquote>あ<br>https://example.com/x</blockquote>${replies.joinToString("")}</div>"""

class ThreadParserTest {
    private val url = BOARD.url + "res/1.htm"

    @Test
    fun readsOpeningPostAndRepliesInOrder() {
        val posts = ThreadParser.parse(
            doc(
                threadPage(
                    reply(2, "い<br><font color=\"#789922\">&gt;あ</font>", date = "26/12/10(木)18:13:44 ID:abc"),
                    reply(3, "う", head = """<br><a href="/b/src/3.webm">3.webm</a><br><a href="/b/src/3.webm"><img src='/b/thumb/3s.jpg'></a>"""),
                ),
                url,
            ),
        )
        assertEquals(listOf("1", "2", "3"), posts.map { it.id })
        val time = Instant.parse("2026-12-10T09:13:44Z").toEpochMilli()
        assertEquals(time, posts[0].createdAt)
        assertEquals(time, posts[1].createdAt)
        assertEquals("としあき", posts[0].author)
        assertNull(posts[1].author)
        assertEquals("https://may.2chan.net/b/thumb/1s.jpg", posts[0].thumbnail)
        assertNull(posts[1].thumbnail)
        assertEquals(
            listOf(
                Paragraph.ImageInfo("https://may.2chan.net/b/thumb/1s.jpg", "https://may.2chan.net/b/src/1.jpg"),
                Paragraph.Text("あ"),
                Paragraph.Link("https://example.com/x"),
            ),
            posts[0].content,
        )
        assertEquals(listOf(Paragraph.Text("い"), Paragraph.Quote(">あ")), posts[1].content)
        assertEquals(Paragraph.VideoInfo("https://may.2chan.net/b/src/3.webm"), posts[2].content.first())
        assertEquals(emptyList<Any>(), posts.flatMap { it.comments })
    }

    @Test(expected = IllegalStateException::class)
    fun unexpectedThreadPageFails() {
        ThreadParser.parse(doc("<p>maintenance</p>", url))
    }
}
