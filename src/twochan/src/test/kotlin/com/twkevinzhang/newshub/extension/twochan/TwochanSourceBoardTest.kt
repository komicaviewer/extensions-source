package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.model.BoardPageRequest
import com.twkevinzhang.extension_api.model.BoardQuery
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TwochanSourceBoardTest {
    private val menu = "https://www.2chan.net/bbsmenu.html" to
        """<a href="https://may.2chan.net/27/futaba.htm">ねこ</a>
           <a href="https://may.2chan.net/b/futaba.htm">二次元裏</a>"""

    private fun query(text: String) = BoardPageRequest(BoardQuery(text))

    @Test
    fun searchMatchesNameOrHostPathIgnoringCase() = runBlocking {
        val source = FakeSite(mapOf(menu)).source
        assertEquals(listOf("ねこ"), source.getBoardPage(query("ねこ")).boards.map { it.name })
        assertEquals(listOf("二次元裏"), source.getBoardPage(query("MAY/B")).boards.map { it.name })
        assertEquals(2, source.getBoardPage(query("")).boards.size)
    }

    @Test
    fun pagesThroughBoardsWithoutHostEpoch() = runBlocking {
        val source = FakeSite(mapOf(menu)).source
        val first = source.getBoardPage(BoardPageRequest(pageSize = 1))
        val second = source.getBoardPage(BoardPageRequest(pageSize = 1, pageToken = first.nextPageToken))
        assertEquals(listOf("二次元裏"), second.boards.map { it.name })
        assertNull(second.nextPageToken)
    }

    @Test
    fun cachesMenuUntilRefresh() = runBlocking {
        val site = FakeSite(mapOf(menu))
        site.source.getBoardPage(BoardPageRequest(contextEpoch = "e"))
        site.source.getBoardPage(BoardPageRequest(contextEpoch = "e"))
        assertEquals(1, site.requests.size)
        site.source.getBoardPage(BoardPageRequest(contextEpoch = "e", refresh = true))
        assertEquals(2, site.requests.size)
    }
}
