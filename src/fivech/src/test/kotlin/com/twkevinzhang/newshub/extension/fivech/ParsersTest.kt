package com.twkevinzhang.newshub.extension.fivech

import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.extension_api.model.Paragraph
import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val SOURCE = "s"
private val BOARD = Board(SOURCE, "https://egg.5ch.io/software/", "ソフトウェア")

class ParsersTest {
    private fun post(body: String, date: String = "2026/10/17(土) 13:40:47.75 ID:Ep9oA9tj0") =
        DatParser.parse("名無し<>sage<>$date<>$body<>題").posts.single()

    @Test
    fun menuKeepsOnlyBoardsOnAllowedHosts() {
        val categories = BoardMenuParser.parse(MENU_JSON, SOURCE)
        assertEquals(listOf("PC等", "BBSPINK"), categories.map { it.name })
        assertEquals(listOf("ソフトウェア", "Linux"), categories[0].boards.map { it.name })
        assertEquals("https://mercury.bbspink.com/avplus/", categories[1].boards.single().url)
    }

    @Test
    fun subjectKeepsSiteOrderAndSplitsReplyCount() {
        val summaries = SubjectParser.parse(
            "1792212047.dat<>Firefox (Part) &amp; 410  (841)\n9245000000.dat<>お知らせ (1)\ngarbage\n",
            BOARD,
            SOURCE,
        )
        assertEquals(
            listOf(
                "https://egg.5ch.io/test/read.cgi/software/1792212047/",
                "https://egg.5ch.io/test/read.cgi/software/9245000000/",
            ),
            summaries.map { it.id },
        )
        assertEquals("Firefox (Part) & 410", summaries[0].title)
        assertEquals(840, summaries[0].replyCount)
        assertNull(summaries[1].replyCount)
        // The host re-sorts by createdAt, which would destroy the site's bump order.
        assertNull(summaries[0].createdAt)
    }

    @Test
    fun datReadsTitleAuthorTimeAndNumbersPostsByLine() {
        val thread = DatParser.parse(
            "名無し </b>(ﾜｯﾁｮｲ)<b><>sage<>2026/10/17(土) 13:40:47.75 ID:abc<> a <br> b <>題 &amp; 名\n" +
                "あぼーん<>あぼーん<>あぼーん<>あぼーん<>\n",
        )
        assertEquals("題 & 名", thread.title)
        assertEquals(listOf("1", "2"), thread.posts.map { it.id })
        assertEquals("名無し (ﾜｯﾁｮｲ) ID:abc", thread.posts[0].author)
        assertEquals(OffsetDateTime.parse("2026-10-17T13:40:47.75+09:00").toInstant().toEpochMilli(), thread.posts[0].createdAt)
        assertEquals(listOf(Paragraph.Text("a"), Paragraph.Text("b")), thread.posts[0].content)
        assertEquals("あぼーん", thread.posts[1].author)
        assertNull(thread.posts[1].createdAt)
    }

    @Test
    fun anchorsBecomeReplyToEarlierOrLaterPosts() {
        val posts = DatParser.parse(
            "a<>m<>d<> one <>t\n" +
                "a<>m<>d<> <a href=\"../test/read.cgi/software/1/1\" target=\"_blank\">&gt;&gt;1</a>更新 <>\n" +
                "a<>m<>d<> &gt;&gt;1-2 <br> &gt;引用 <br> &gt;&gt;999 <>\n",
        ).posts
        assertEquals(listOf(Paragraph.ReplyTo("1"), Paragraph.Text("更新")), posts[1].content)
        assertEquals(
            listOf(Paragraph.ReplyTo("1"), Paragraph.Quote("引用"), Paragraph.Text(">>999")),
            posts[2].content,
        )
    }

    @Test
    fun urlsBecomeImagesVideosAndLinks() {
        assertEquals(
            listOf(
                Paragraph.ImageInfo(null, "https://i.imgur.com/a.png"),
                Paragraph.ImageInfo(null, "https://x.test/b.JPG?s=1"),
                Paragraph.VideoInfo("https://youtu.be/abc", Paragraph.VideoInfo.Site.YOUTUBE),
                Paragraph.Link("https://example.com/"),
                Paragraph.Text("見て https://x.test/c.gif"),
                Paragraph.ImageInfo(null, "https://x.test/c.gif"),
            ),
            post(
                " ttps://i.imgur.com/a.png <br> http://x.test/b.JPG?s=1 <br> https://youtu.be/abc " +
                    "<br> https://example.com/ <br> 見て https://x.test/c.gif ",
            ).content,
        )
    }
}
