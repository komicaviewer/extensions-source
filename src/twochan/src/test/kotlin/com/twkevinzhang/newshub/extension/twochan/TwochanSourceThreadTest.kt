package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.model.Paragraph
import com.twkevinzhang.extension_api.model.ThreadSummary
import com.twkevinzhang.newshub.extension.runtime.SourceSiteUnavailableException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class TwochanSourceThreadTest {
    private val summary = ThreadSummary("s", BOARD.url, "${BOARD.url}res/1.htm", null, null, null, 0, null, null, emptyList())
    private val url = BOARD.url + "res/1.htm"

    @Test
    fun loadsThreadWithResolvedQuotes() = runBlocking {
        val html = threadPage(
            """<table><tr><td class="rtd"><span class="cno">No.2</span><blockquote>&gt;あ</blockquote></td></tr></table>""",
        )
        val source = FakeSite(mapOf(url to html)).source
        val thread = source.getThread(summary)
        assertEquals(url, thread.url)
        assertEquals(url, source.getWebUrl(summary))
        assertEquals(Paragraph.ReplyTo("1"), thread.posts[1].content.first())
    }

    @Test(expected = SourceSiteUnavailableException::class)
    fun goneThreadFails(): Unit = runBlocking {
        FakeSite(emptyMap()).source.getThread(summary)
    }
}
