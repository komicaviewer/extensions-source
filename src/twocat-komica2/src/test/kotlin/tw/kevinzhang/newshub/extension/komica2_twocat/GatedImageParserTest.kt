package tw.kevinzhang.newshub.extension.twocat.komica2

import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import tw.kevinzhang.extension_api.model.Paragraph
import tw.kevinzhang.newshub.extension.twocat.komica2.pixmicat.Komica2PixmicatEngine

class GatedImageParserTest {
    @Test
    fun `script-filled attachment resolves to the thumbnail of its real board`() {
        for (name in listOf("1796316438623.jpg", "1796321599823.mp4")) {
            val engine = Komica2PixmicatEngine()
            // Gated pages are served under a random decoy path, never the real board slug.
            val request = Request.Builder().url("https://2cat.uk/granblue/").build()

            val post = engine.createThreadSummariesParser(engine.createUrlParser())
                .parse(page(name).toResponseBody(), request)
                .single()

            val expected = "https://img.2cat.uk/futa/thumb/${name.substringBefore('.')}s.jpg"
            val image = post.content.filterIsInstance<Paragraph.ImageInfo>().single()
            assertEquals(expected, image.thumb)
            assertEquals(expected, image.raw)
        }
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
