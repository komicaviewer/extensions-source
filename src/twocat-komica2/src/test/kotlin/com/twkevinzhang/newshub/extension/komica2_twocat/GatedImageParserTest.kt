package com.twkevinzhang.newshub.extension.twocat.komica2

import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import com.twkevinzhang.extension_api.model.Paragraph
import com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.Komica2PixmicatEngine

class GatedImageParserTest {
    @Test
    fun `script-filled image resolves to the thumbnail of its real board`() {
        val post = parse("1796316438623.jpg")

        val expected = "https://img.2cat.uk/futa/thumb/1796316438623s.jpg"
        val image = post.content.filterIsInstance<Paragraph.ImageInfo>().single()
        assertEquals(expected, image.thumb)
        assertEquals(expected, image.raw)
    }

    @Test
    fun `script-filled video keeps its viewer page on the real board`() {
        for (name in listOf("1796321599823.mp4", "1796321599824.webm")) {
            val post = parse(name)

            assertEquals(
                listOf(Paragraph.VideoInfo("https://img.2cat.uk/futa/src/$name")),
                post.content.filter { it is Paragraph.ImageInfo || it is Paragraph.VideoInfo },
            )
        }
    }

    private fun parse(name: String) = Komica2PixmicatEngine().let { engine ->
        // Gated pages are served under a random decoy path, never the real board slug.
        engine.createThreadSummariesParser(engine.createUrlParser())
            .parse(page(name).toResponseBody(), Request.Builder().url("https://2cat.uk/granblue/").build())
            .single()
    }

    private fun page(name: String) = """
        <div id="threads">
          <div class="threadpost reply" id="r42">
            <a href="#" title="$name" class="imglink"><img class="img" src="//www.2cat.org/share/trans.png"></a>
            <span class="title">Fixture</span> [25/01/01(三)12:00 ID:fixture]
            <a href="/futa/?res=42&amp;no=42" class="report-btn">檢舉</a>
            <div class="quote">fixture text</div>
          </div>
        </div>
    """.trimIndent()
}
