package com.twkevinzhang.newshub.extension.gamer

import org.junit.Assert.assertEquals
import org.junit.Test
import com.twkevinzhang.extension_api.model.Paragraph

class GamerCommentContentTest {
    @Test
    fun replyTagShowsFloorAndNickAndStickerBecomesImage() {
        val paragraphs = commentParagraphs(
            "#B2:4018484# https://im.bahamut.com.tw/sticker/1173/01.png",
            mapOf("4018484" to "晨曦之星"),
        )
        assertEquals(
            listOf(
                Paragraph.Text("B2(晨曦之星)"),
                Paragraph.ImageInfo(raw = "https://im.bahamut.com.tw/sticker/1173/01.png"),
            ),
            paragraphs,
        )
    }

    @Test
    fun unknownReplyTargetShowsFloorOnly() {
        assertEquals(
            listOf(Paragraph.Text("B44 好的 謝謝")),
            commentParagraphs("#B44:3659777# 好的 謝謝", emptyMap()),
        )
    }

    @Test
    fun imagesKeepReadingOrderAndOtherLinksStayText() {
        val paragraphs = commentParagraphs(
            "看這 https://truth.bahamut.com.tw/s01/a.JPG 跟 https://example.com/p?id=1 還有 https://x.test/b.webp?w=1",
            emptyMap(),
        )
        assertEquals(
            listOf(
                Paragraph.Text("看這"),
                Paragraph.ImageInfo(raw = "https://truth.bahamut.com.tw/s01/a.JPG"),
                Paragraph.Text("跟 https://example.com/p?id=1 還有"),
                Paragraph.ImageInfo(raw = "https://x.test/b.webp?w=1"),
            ),
            paragraphs,
        )
    }
}
