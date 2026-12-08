package com.twkevinzhang.newshub.extension.twocat.komica2

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import com.twkevinzhang.extension_api.model.Paragraph
import com.twkevinzhang.newshub.extension.twocat.komica2.model.Komica2TwocatBoards
import com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.Komica2PixmicatEngine
import com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.toTimestamp

class PushPostParserTest {
    private val engine = Komica2PixmicatEngine()

    private fun parse() = engine.createThreadParser(engine.createUrlParser()).parse(
        FIXTURE.toResponseBody(),
        engine.createThreadRequestBuilder(Komica2TwocatBoards.all.first { it.url == "https://2cat.org/~gifura/" })
            .setUrl("https://2cat.org/~gifura/?res=49323".toHttpUrl())
            .build(),
    )

    @Test
    fun `push posts become comments, not post content`() {
        val head = parse().first()

        assertEquals(listOf("居然復活了嗎!?"), head.content.map { (it as Paragraph.Text).content.trim() })
        assertEquals(listOf("xUospaM6", "yz8jemD6"), head.comments.map { it.author })
        assertEquals(
            listOf(Paragraph.Text("( ﾟ∀ﾟ) ＜裡版的GIF板一直沒死過啊")),
            head.comments.first().content,
        )
        assertEquals(listOf("49323:push:0", "49323:push:1"), head.comments.map { it.id })
        assertEquals(
            "2026/11/25 04:59".toTimestamp("yyyy/MM/dd HH:mm"),
            head.comments.first().createdAt,
        )
    }

    @Test
    fun `push dates without a year roll over after the post`() {
        val reply = parse()[1]

        assertEquals(
            listOf("2026/12/31 23:00", "2027/01/02 08:00").map { it.toTimestamp("yyyy/MM/dd HH:mm") },
            reply.comments.map { it.createdAt },
        )
    }

    private companion object {
        val FIXTURE = """
            <div id="threads">
              <div class="threadpost reply" id="r49323">
                <span class="title">無標題</span> [26/11/09(一)19:57 ID:JYSCWGo.]
                <div class="quote" id="q49323">居然復活了嗎!?<hr class='push_line'/><div class='push_area'><div style="display:none"><div class="push_par">( ﾟ∀ﾟ) ＜裡版的GIF板一直沒死過啊　<font color="#EEAA66">(11/25 04:59 xUospaM6)</font></div></div><div class="push_par">( ﾟ∀ﾟ) ＜詳細希望　<font color="#EEAA66">(12/04 17:41 yz8jemD6)</font></div></div></div>
              </div>
              <div class="reply" id="r49400">
                <span class="title">無標題</span> [26/12/20(日)10:00 ID:abc]
                <div class="quote" id="q49400">reply<hr class='push_line'/><div class='push_area'><div class="push_par">( ﾟ∀ﾟ) ＜a　<font color="#EEAA66">(12/31 23:00 p1)</font></div><div class="push_par">( ﾟ∀ﾟ) ＜b　<font color="#EEAA66">(01/02 08:00 p2)</font></div></div></div>
              </div>
            </div>
        """.trimIndent()
    }
}
