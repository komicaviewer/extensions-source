package com.twkevinzhang.newshub.extension.ptt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.twkevinzhang.extension_api.model.CommentReaction
import com.twkevinzhang.extension_api.model.Paragraph
import com.twkevinzhang.extension_api.model.RichTextColor
import com.twkevinzhang.extension_api.model.RichTextEmphasis
import com.twkevinzhang.extension_api.model.RichTextLayout
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class PttParserTest {
    private val parser = PttParser(Clock.fixed(Instant.parse("2026-07-21T00:00:00Z"), ZoneId.of("Asia/Taipei")))

    @Test
    fun `board parser skips deleted and untrusted articles while preserving previous anchor`() {
        val listing = parser.parseBoardListing(fixture("board.html"), "Stock", "icon")

        assertEquals(1, listing.summaries.size)
        assertEquals("https://www.ptt.cc/bbs/Stock/M.1720000000.A.ABC.html", listing.summaries.single().id)
        assertEquals(100, listing.summaries.single().commentCount)
        assertEquals(1_720_000_000_000L, listing.summaries.single().createdAt)
        assertEquals(7123, listing.previousPageIndex)
    }

    @Test
    fun `thread parser maps article to Post and push variants to Comments`() {
        val page = parser.parseThreadPage(
            fixture("thread.html"),
            "https://www.ptt.cc/bbs/Stock/M.1720000000.A.ABC.html",
            "icon",
        )

        assertEquals(null, page.nextPageToken)
        assertEquals(1, page.posts.size)
        val post = page.posts.single()
        assertEquals("M.1720000000.A.ABC", post.id)
        assertEquals("alice (Alice)", post.author)
        assertEquals(3, post.comments.size)
        assertEquals(
            listOf(CommentReaction.UP, CommentReaction.DOWN, CommentReaction.NEUTRAL),
            post.comments.map { it.reaction },
        )
        assertEquals(
            listOf("很好", "不同意", "路過"),
            post.comments.map { (it.content.single() as Paragraph.Text).content },
        )
        assertTrue(post.content.any { it is Paragraph.ImageInfo && it.raw == "https://i.imgur.com/example.jpg" })
        assertTrue(post.content.any { it is Paragraph.VideoInfo && it.site == Paragraph.VideoInfo.Site.YOUTUBE })
        assertTrue(post.content.filterIsInstance<Paragraph.RichText>().any { rich ->
            rich.runs.any { it.linkUrl == "https://youtu.be/dQw4w9WgXcQ" }
        })
        assertTrue(post.content.filterIsInstance<Paragraph.RichText>().any { rich ->
            rich.runs.any { it.text == "link" && it.linkUrl == "https://example.com/page" }
        })
        assertFalse(post.content.filterIsInstance<Paragraph.RichText>().any { rich ->
            rich.runs.any { "發信站" in it.text }
        })
    }

    @Test
    fun `thread parser preserves PTT preformatted rich text while leaving media and comments unchanged`() {
        val page = parser.parseThreadPage(
            fixture("thread-rich.html"),
            "https://www.ptt.cc/bbs/Stock/M.1720000000.A.ABC.html",
            "icon",
        )
        val post = page.posts.single()
        val richParagraphs = post.content.filterIsInstance<Paragraph.RichText>()
        val runs = richParagraphs.flatMap { it.runs }

        assertTrue(richParagraphs.all { it.layout == RichTextLayout.PREFORMATTED_WRAP })
        assertEquals(
            "前綴 紅亮綠黃青\n  保留  連續空白\n\n\n連結文字\nhttps://i.imgur.com/example.jpg",
            richParagraphs.first().runs.joinToString("") { it.text },
        )
        assertTrue(runs.any { it.text == "紅" && it.color == RichTextColor.RED })
        assertTrue(runs.any {
            it.text == "亮綠" &&
                it.color == RichTextColor.GREEN &&
                it.emphasis == RichTextEmphasis.BRIGHT
        })
        assertTrue(runs.any { it.text == "黃" && it.color == RichTextColor.YELLOW })
        assertTrue(runs.any { it.text == "青" && it.color == RichTextColor.CYAN })
        assertTrue(runs.any {
            it.text == "連結文字" &&
                it.color == RichTextColor.MAGENTA &&
                it.linkUrl == "https://example.com/page"
        })
        assertTrue(runs.any { "※ 發信站: 正文示例不可刪除" in it.text })
        assertFalse(runs.any { "批踢踢實業坊(ptt.cc)" in it.text || "※ 文章網址:" in it.text })
        assertEquals(1, post.content.filterIsInstance<Paragraph.ImageInfo>().size)
        assertEquals(1, post.content.filterIsInstance<Paragraph.VideoInfo>().size)
        assertEquals("很好", (post.comments.single().content.single() as Paragraph.Text).content)
    }

    @Test
    fun `thread parser does not repeat images PTT already embeds after their links`() {
        val html = """
            <div id="main-content"><a href="https://i.verb.tw/H94yTtMT.jpg">https://i.verb.tw/H94yTtMT.jpg</a>
            <div class="richcontent"><img src="https://i.verb.tw/H94yTtMT.jpg" alt="" /></div>
            <a href="https://imgur.com/abc1234">https://imgur.com/abc1234</a>
            <div class="richcontent"><img src="//i.imgur.com/abc1234.jpg" alt="" /></div></div>
        """.trimIndent()

        val post = parser.parseThreadPage(
            html,
            "https://www.ptt.cc/bbs/C_Chat/M.1796491587.A.EDD.html",
            "icon",
        ).posts.single()

        assertEquals(
            listOf("https://i.verb.tw/H94yTtMT.jpg", "https://i.imgur.com/abc1234.jpg"),
            post.content.filterIsInstance<Paragraph.ImageInfo>().map { it.raw },
        )
    }

    @Test
    fun `thread parser keeps normalized direct image URLs clickable before rendering images`() {
        val post = parser.parseThreadPage(
            fixture("thread-imgur-images.html"),
            "https://www.ptt.cc/bbs/C_Chat/M.1784831832.A.90E.html",
            "icon",
        ).posts.single()
        val expectedUrls = listOf(
            "https://i.imgur.com/4rRHUNk.jpg",
            "https://i.imgur.com/5RiEpg7.jpg",
            "https://i.imgur.com/3ANfpMk.jpg",
            "https://cdn.example.com/3Y1InCJ.webp",
        )
        val imageUrls = post.content.filterIsInstance<Paragraph.ImageInfo>().map { it.raw }
        val linkedRuns = post.content.filterIsInstance<Paragraph.RichText>()
            .flatMap { it.runs }
            .filter { it.linkUrl != null }

        assertEquals(expectedUrls, imageUrls)
        assertEquals(expectedUrls, linkedRuns.map { it.text })
        assertEquals(expectedUrls, linkedRuns.map { it.linkUrl })
        assertEquals(
            expectedUrls.joinToString(separator = "\n", postfix = "\n") + "圖片後的文字\n\n",
            post.content.filterIsInstance<Paragraph.RichText>().joinToString("") { rich ->
                rich.runs.joinToString("") { it.text }
            },
        )
        imageUrls.forEachIndexed { index, url ->
            val imageIndex = post.content.indexOfFirst { it is Paragraph.ImageInfo && it.raw == url }
            val preceding = post.content[imageIndex - 1] as Paragraph.RichText
            assertEquals(url, preceding.runs.last().text)
            assertEquals(url, preceding.runs.last().linkUrl)
            assertEquals(index, post.content.filterIsInstance<Paragraph.ImageInfo>().indexOfFirst { it.raw == url })
        }
    }

    private fun fixture(name: String): String = requireNotNull(javaClass.getResource("/ptt/$name"))
        .readText()
}
