package com.twkevinzhang.newshub.extension.twochan

import org.junit.Assert.assertEquals
import org.junit.Test

class BoardMenuParserTest {
    private val menuUrl = "https://www.2chan.net/bbsmenu.html"

    @Test
    fun parsesAllowedBoardsInMenuOrderWithoutDuplicates() {
        val html = """<a href="https://may.2chan.net/27/futaba.htm" target="cont">ねこ</a>
            <a href="https://may.2chan.net/b/futaba.htm"><span>二次元裏</span></a>
            <a href="https://may.2chan.net/27/futaba.htm">ねこ</a>
            <a href="https://ipv6.2chan.net/54/futaba.htm">v6</a>
            <a href="https://dec.2chan.net/up/up.htm">あぷ</a>
            <a href="https://evil.example/b/futaba.htm">x</a>"""
        val boards = BoardMenuParser.parse(doc(html, menuUrl), "s")
        assertEquals(listOf("ねこ", "二次元裏"), boards.map { it.name })
        assertEquals("https://may.2chan.net/27/", boards[0].url)
        assertEquals("may/27", boards[0].description)
        assertEquals("s", boards[0].sourceId)
    }

    @Test(expected = IllegalStateException::class)
    fun emptyMenuFails() {
        BoardMenuParser.parse(doc("<p>maintenance</p>", menuUrl), "s")
    }

    @Test
    fun decodesVendorCharacters() {
        assertEquals("①～髙", doc("<p>①～髙</p>", menuUrl).selectFirst("p")!!.text())
    }
}
