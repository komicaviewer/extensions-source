package com.twkevinzhang.newshub.extension.fivech

import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.extension_api.model.BoardPageRequest
import com.twkevinzhang.extension_api.model.BoardQuery
import com.twkevinzhang.extension_api.model.ThreadSummary
import com.twkevinzhang.extension_api.model.ThreadSummaryPageRequest
import com.twkevinzhang.newshub.extension.runtime.SourceSiteUnavailableException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

private const val MENU = "https://menu.5ch.io/bbsmenu.json"
private const val DAT = "https://egg.5ch.io/software/dat/1771526690.dat"
private const val OLD_DAT = "https://egg.5ch.io/software/oyster/1771/1771526690.dat"
private const val LINE = "a<>m<>d<> body <>題\n"

class FivechSourceTest {
    private fun summary(url: String) =
        ThreadSummary("s", "https://egg.5ch.io/software/", url, "題", null, null, null, null, null, emptyList())

    private val thread = summary("https://egg.5ch.io/test/read.cgi/software/1771526690/")

    @Test
    fun browsesCategoriesAndSearchesBoards() = runBlocking {
        val source = FakeSite(mapOf(MENU to MENU_JSON)).source
        assertEquals(listOf("PC等", "BBSPINK"), source.getBoardCategories().map { it.name })
        suspend fun names(text: String, category: String? = null) =
            source.getBoardPage(BoardPageRequest(BoardQuery(text, category))).boards.map { it.name }
        assertEquals(listOf("ソフトウェア", "Linux", "AV+"), names(""))
        assertEquals(listOf("AV+"), names("", "BBSPINK"))
        assertEquals(listOf("Linux"), names("LINUX"))
    }

    @Test
    fun pagesThreadsThirtyAtATime() = runBlocking {
        val subject = (1..31).joinToString("") { "${1700000000 + it}.dat<>t$it (2)\n" }
        val source = FakeSite(mapOf("https://egg.5ch.io/software/subject.txt" to subject)).source
        val board = Board("s", "https://egg.5ch.io/software/", "x")
        val first = source.getThreadSummaryPage(ThreadSummaryPageRequest(board))
        assertEquals(30, first.summaries.size)
        val second = source.getThreadSummaryPage(ThreadSummaryPageRequest(board, pageToken = first.nextPageToken))
        assertEquals(listOf("t31"), second.summaries.map { it.title })
        assertNull(second.nextPageToken)
    }

    @Test
    fun fallsBackToOysterForArchivedThreads() = runBlocking {
        val site = FakeSite(mapOf(OLD_DAT to LINE))
        assertEquals("題", site.source.getThread(thread).title)
        assertEquals(listOf(DAT, OLD_DAT), site.requests)
    }

    @Test
    fun rewritesOldNetDomain() = runBlocking {
        val site = FakeSite(mapOf(DAT to LINE))
        site.source.getThread(summary("https://egg.5ch.net/test/read.cgi/software/1771526690/l50"))
        assertEquals(listOf(DAT), site.requests)
    }

    @Test
    fun surfacesLegalBlock() {
        val site = FakeSite(emptyMap(), errorCode = 451)
        val error = assertThrows(SourceSiteUnavailableException::class.java) {
            runBlocking { site.source.getThread(thread) }
        }
        assertEquals(451, error.statusCode)
        assertEquals(listOf(DAT), site.requests)
    }

    @Test
    fun headlineThreadsOpenTheOriginalThreadOnTheWeb() = runBlocking {
        val headline = summary("https://headline.5ch.io/test/read.cgi/bbyall/1796897482/")
        val original = "https://mi.5ch.io/test/read.cgi/news4vip/1796897482/"
        val dat = "https://headline.5ch.io/bbyall/dat/1796897482.dat"
        val pointer = "a<>m<>d<> body <>題\n★<><>d<> つづきはこちらです <br> $original <br> <>\n"
        assertEquals(original, FakeSite(mapOf(dat to pointer)).source.getWebUrl(headline))
        // Announcements carry no original thread, so the board page is the only page there is.
        assertEquals("https://headline.5ch.io/bbyall/", FakeSite(mapOf(dat to LINE)).source.getWebUrl(headline))
        val site = FakeSite(emptyMap())
        assertEquals(thread.id, site.source.getWebUrl(thread))
        assertEquals(emptyList<String>(), site.requests)
    }

    @Test
    fun headlineThreadsReadTheOriginalThread() = runBlocking {
        val dat = "https://headline.5ch.io/bbyall/dat/1796897482.dat"
        val originalDat = "https://mi.5ch.io/news4vip/dat/1796897482.dat"
        val pointer = "a<>m<>d<> digest <>題\n★<><>d<> つづきはこちらです <br> " +
            "https://mi.5ch.io/test/read.cgi/news4vip/1796897482/ <br> <>\n"
        val headline = summary("https://headline.5ch.io/test/read.cgi/bbyall/1796897482/")
        val full = FakeSite(mapOf(dat to pointer, originalDat to LINE.repeat(3))).source.getThread(headline)
        assertEquals(3, full.posts.size)
        assertEquals(headline.id, full.id)
        // The original is gone from both dat and oyster: the digest is all that is left.
        assertEquals(2, FakeSite(mapOf(dat to pointer)).source.getThread(headline).posts.size)
    }
}
