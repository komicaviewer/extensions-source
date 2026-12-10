package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.extension_api.model.Paragraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

val BOARD = Board("s", "https://may.2chan.net/b/", "二次元裏")

fun indexThread(no: Int, subject: String = "無念", image: String = "", extra: String = "") =
    """<div class="thre" data-res="$no">$image<span class="csb">$subject</span>Name<span class="cnm">としあき</span><span class="cnw">26/12/10(木)18:13:44</span><span class="cno">No.$no</span>
<blockquote>本文$no</blockquote>$extra</div>"""

const val IMAGE = """画像ファイル名：<a href="/b/src/1.jpg">1.jpg</a>-(1 B)<br><a href="/b/src/1.jpg"><img src='/b/thumb/1s.jpg'></a>"""

const val REPLIES = """<span class="maxres"></span><font color="#707070">レス5件省略。全て読むには返信ボタンを押してください。</font><br>
<table><tr><td class="rts">…</td><td class="rtd"><a href="/b/src/9.jpg"><img src='/b/thumb/9s.jpg'></a><blockquote>回</blockquote></td></tr></table>"""

const val CATALOG = """<table border=1 id='cattable'><tr>
<td><a href='res/100.htm'><img src='/b/cat/1s.jpg'></a><br><small>健康促進</small><br><font size=2>53</font></td>
<td><a href='res/101.htm'><img src='/b/cat/2s.jpg'></a><br><font size=2>0</font></td></tr></table>"""

class ThreadListParserTest {
    private val url = BOARD.url + "futaba.htm"

    @Test
    fun readsOpeningPostsInSiteOrderWithoutTimestamps() {
        val html = indexThread(100, image = IMAGE, extra = REPLIES) + indexThread(50, subject = "題")
        val (first, second) = ThreadListParser.parseIndex(doc(html, url), BOARD, "s")
        assertEquals("${BOARD.url}res/100.htm", first.id)
        assertNull(first.title)
        assertEquals("としあき", first.author)
        assertNull(first.createdAt)
        assertEquals(6, first.commentCount)
        assertEquals("https://may.2chan.net/b/thumb/1s.jpg", first.thumbnail)
        assertEquals("https://may.2chan.net/b/src/1.jpg", first.rawImage)
        assertEquals(listOf(Paragraph.Text("本文100")), first.previewContent)
        assertEquals("${BOARD.url}res/50.htm", second.id)
        assertEquals("題", second.title)
        assertNull(second.thumbnail)
        assertEquals(0, second.commentCount)
    }

    @Test
    fun replyImageIsNotUsedForAnImagelessThread() {
        assertNull(ThreadListParser.parseIndex(doc(indexThread(1, extra = REPLIES), url), BOARD, "s")[0].thumbnail)
    }

    @Test(expected = IllegalStateException::class)
    fun unexpectedIndexPageFails() {
        ThreadListParser.parseIndex(doc("<p>maintenance</p>", url), BOARD, "s")
    }

    @Test
    fun readsCatalogCells() {
        val (first, second) = ThreadListParser.parseCatalog(doc(CATALOG, url), BOARD, "s")
        assertEquals("${BOARD.url}res/100.htm", first.id)
        assertEquals("健康促進", first.title)
        assertEquals(53, first.commentCount)
        assertEquals("https://may.2chan.net/b/thumb/1s.jpg", first.thumbnail)
        assertNull(first.author)
        assertNull(second.title)
        assertEquals(0, second.commentCount)
    }

    @Test(expected = IllegalStateException::class)
    fun catalogWithUnreadableCellsFails() {
        val html = """<table id="cattable"><tr><td><div><a href="res/1.htm"><img src="/b/cat/1s.jpg"></a></div></td></tr></table>"""
        ThreadListParser.parseCatalog(doc(html, url), BOARD, "s")
    }

    @Test(expected = IllegalStateException::class)
    fun unexpectedCatalogPageFails() {
        ThreadListParser.parseCatalog(doc("<p>maintenance</p>", url), BOARD, "s")
    }
}
