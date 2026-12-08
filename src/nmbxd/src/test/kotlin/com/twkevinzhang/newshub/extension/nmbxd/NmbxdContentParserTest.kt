package com.twkevinzhang.newshub.extension.nmbxd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.twkevinzhang.extension_api.model.Paragraph

class NmbxdContentParserTest {
    @Test fun `reply reference inside font becomes ReplyTo`() {
        val html = "<font color=\"#789922\">&gt;&gt;No.50286677</font> 公告汇总串<br>"

        assertEquals(
            listOf(Paragraph.ReplyTo("50286677"), Paragraph.Text("公告汇总串")),
            NmbxdContentParser.parse(html),
        )
    }

    @Test fun `bare reply reference without font becomes ReplyTo`() {
        assertEquals(
            listOf(Paragraph.ReplyTo("123"), Paragraph.Text("你说得对")),
            NmbxdContentParser.parse("&gt;&gt;No.123<br />\n你说得对"),
        )
    }

    @Test fun `br variants split paragraphs`() {
        assertEquals(
            listOf(Paragraph.Text("a"), Paragraph.Text("b"), Paragraph.Text("c")),
            NmbxdContentParser.parse("a<br />\nb<br>\r\nc"),
        )
    }

    @Test fun `blank lines collapse and are dropped`() {
        assertEquals(
            listOf(Paragraph.Text("a"), Paragraph.Text("b")),
            NmbxdContentParser.parse("a<br><br>\r\n<br>  <br>b<br>"),
        )
    }

    @Test fun `anchor becomes Link`() {
        val result = NmbxdContentParser.parse("下载：<a href=\"https://app.nmbxd.com\" target=\"_blank\">x</a>")

        assertTrue(result.contains(Paragraph.Link("https://app.nmbxd.com")))
        assertTrue(result.contains(Paragraph.Text("下载：")))
    }

    @Test fun `entities decoded and tags stripped`() {
        assertEquals(
            listOf(Paragraph.Text("粗&小")),
            NmbxdContentParser.parse("<b>粗</b>&amp;<small>小</small>"),
        )
    }

    @Test fun `plainText strips html showName`() {
        assertEquals(
            "任天堂NS",
            NmbxdContentParser.plainText("任天堂<font color=\"DeepSkyBlue\">N</font><font color=\"red\">S</font>"),
        )
        assertNull(NmbxdContentParser.plainText(""))
        assertNull(NmbxdContentParser.plainText("  "))
        assertNull(NmbxdContentParser.plainText(null))
    }

    @Test fun `parseTime uses Shanghai zone`() {
        assertEquals(1665933267000L, NmbxdContentParser.parseTime("2022-10-16(日)23:14:27"))
        assertNull(NmbxdContentParser.parseTime("garbage"))
        assertNull(NmbxdContentParser.parseTime(null))
    }

    @Test fun `leading spaces kept for ascii art`() {
        assertEquals(
            listOf(Paragraph.Text("　 ∧＿∧"), Paragraph.Text("  （´・ω・）")),
            NmbxdContentParser.parse("　 ∧＿∧<br />\n  （´・ω・）<br>"),
        )
    }
}
