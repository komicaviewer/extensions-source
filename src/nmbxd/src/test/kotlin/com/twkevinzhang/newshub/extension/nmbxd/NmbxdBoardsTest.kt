package com.twkevinzhang.newshub.extension.nmbxd

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NmbxdBoardsTest {
    private val groups: List<NmbForumGroup> =
        Gson().fromJson(fixture("forums.json"), object : TypeToken<List<NmbForumGroup>>() {}.type)
    private val timelines: List<NmbTimeline> =
        Gson().fromJson(fixture("tl.json"), object : TypeToken<List<NmbTimeline>>() {}.type)
    private val entries = NmbxdBoards.catalog(SOURCE_ID, groups, timelines)

    @Test fun `categories list timeline first then forum groups`() {
        assertEquals(
            listOf("时间线", "综合", "亚文化", "创作", "游戏", "生活", "管理"),
            NmbxdBoards.categories(groups).map { it.name },
        )
        assertEquals(NmbxdBoards.TIMELINE_CATEGORY_ID, NmbxdBoards.categories(groups).first().id)
    }

    @Test fun `catalog groups forums under fgroup categories and skips placeholder`() {
        val tech = entries.single { it.board.url == NmbxdUrls.forumWebUrl(30) }
        assertEquals("group:4", tech.categoryId)
        assertEquals("技术宅(代码)", tech.board.name)
        assertFalse(entries.any { it.board.url.endsWith("/id/-1") })
    }

    @Test fun `catalog hides moderator only forums`() {
        assertFalse(entries.any { it.board.url == NmbxdUrls.forumWebUrl(60) })
        assertTrue(entries.any { it.board.url == NmbxdUrls.forumWebUrl(89) })
    }

    @Test fun `html showName becomes plain name and blank showName falls back to name`() {
        assertEquals("任天堂NS", entries.single { it.board.url == NmbxdUrls.forumWebUrl(25) }.board.name)
        assertEquals("综合版1", entries.single { it.board.url == NmbxdUrls.forumWebUrl(4) }.board.name)
    }

    @Test fun `timeline boards are in timeline category`() {
        val timelineBoards = entries.filter { it.categoryId == NmbxdBoards.TIMELINE_CATEGORY_ID }
        assertEquals(7, timelineBoards.size)
        assertEquals("综合线", timelineBoards.first().board.name)
    }

    @Test fun `board urls round trip`() {
        assertEquals(NmbBoardRef.Forum(4), NmbxdBoards.parseBoardUrl(NmbxdUrls.forumWebUrl(4)))
        assertEquals(NmbBoardRef.Timeline(2), NmbxdBoards.parseBoardUrl(NmbxdUrls.timelineWebUrl(2)))
        assertNull(NmbxdBoards.parseBoardUrl("https://example.com/Forum/showf/id/4"))
        assertNull(NmbxdBoards.parseBoardUrl("https://www.nmbxd1.com/t/1"))
    }

    private companion object {
        const val SOURCE_ID = "com.twkevinzhang.newshub.extension.nmbxd"
    }
}
