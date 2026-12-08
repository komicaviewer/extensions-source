package com.twkevinzhang.newshub.extension.twocat.komica2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import com.twkevinzhang.newshub.extension.twocat.komica2.session.parseViewerVideoUrl

class TwocatVideoViewerTest {
    @Test
    fun `viewer page resolves to the cached video`() {
        val html = requireNotNull(javaClass.classLoader!!.getResource("gifura-viewer.html")).readText()

        assertEquals(
            "https://img.2cat.uk/cache/1792014381821.c279cbf53bcfbb87d32f85d60eae649c.mp4",
            parseViewerVideoUrl(html),
        )
    }

    @Test
    fun `viewer page resolves on a small thread stack`() {
        val html = requireNotNull(javaClass.classLoader!!.getResource("gifura-viewer.html")).readText()
        var url: String? = null
        Thread(null, { url = parseViewerVideoUrl(html) }, "small-stack", 128L * 1024).apply {
            start()
            join()
        }

        assertEquals("https://img.2cat.uk/cache/1792014381821.c279cbf53bcfbb87d32f85d60eae649c.mp4", url)
    }

    @Test
    fun `page without a viewer script has no video`() {
        assertNull(parseViewerVideoUrl("<html><body>404</body></html>"))
    }
}
