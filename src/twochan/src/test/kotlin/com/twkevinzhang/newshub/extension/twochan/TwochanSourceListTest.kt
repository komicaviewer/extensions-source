package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.model.ThreadSummaryPageRequest
import com.twkevinzhang.newshub.extension.runtime.SourceSiteUnavailableException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TwochanSourceListTest {
    private val base = BOARD.url

    @Test
    fun normalFeedFollowsSitePages() = runBlocking {
        val site = FakeSite(mapOf("${base}futaba.htm" to indexThread(2), "${base}1.htm" to indexThread(1)))
        val first = site.source.getThreadSummaryPage(ThreadSummaryPageRequest(BOARD))
        val second = site.source.getThreadSummaryPage(ThreadSummaryPageRequest(BOARD, pageToken = first.nextPageToken))
        assertEquals(listOf("${base}res/2.htm", "${base}res/1.htm"), (first.summaries + second.summaries).map { it.id })
        assertEquals(listOf("${base}futaba.htm", "${base}1.htm"), site.requests)
        val end = site.source.getThreadSummaryPage(ThreadSummaryPageRequest(BOARD, pageToken = second.nextPageToken))
        assertEquals(emptyList<String>(), end.summaries.map { it.id })
        assertNull(end.nextPageToken)
    }

    @Test(expected = SourceSiteUnavailableException::class)
    fun serverErrorIsNotAnEmptyPage(): Unit = runBlocking {
        FakeSite(emptyMap(), errorCode = 500).source.getThreadSummaryPage(ThreadSummaryPageRequest(BOARD))
    }

    @Test
    fun catalogFilterReadsOnePage() = runBlocking {
        val site = FakeSite(mapOf("${base}futaba.php?mode=cat" to CATALOG))
        val page = site.source.getThreadSummaryPage(ThreadSummaryPageRequest(BOARD, mapOf("sort" to "catalog")))
        assertEquals(listOf("${base}res/100.htm", "${base}res/101.htm"), page.summaries.map { it.id })
        assertNull(page.nextPageToken)
        assertEquals(listOf("normal", "catalog"), site.source.getThreadFeedFilters(BOARD).single().options.map { it.id })
    }

    @Test(expected = IllegalArgumentException::class)
    fun unknownSortIsRejected(): Unit = runBlocking {
        FakeSite(emptyMap()).source.getThreadSummaryPage(ThreadSummaryPageRequest(BOARD, mapOf("sort" to "x")))
    }
}
