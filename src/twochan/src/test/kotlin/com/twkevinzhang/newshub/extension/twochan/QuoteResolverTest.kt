package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.model.Paragraph
import com.twkevinzhang.extension_api.model.Paragraph.Quote
import com.twkevinzhang.extension_api.model.Paragraph.ReplyTo
import com.twkevinzhang.extension_api.model.Paragraph.Text
import com.twkevinzhang.extension_api.model.Post
import org.junit.Assert.assertEquals
import org.junit.Test

class QuoteResolverTest {
    private fun post(id: String, vararg content: Paragraph) = Post(id, null, null, null, content.toList(), emptyList())

    private fun resolveLast(vararg posts: Post) = QuoteResolver.resolve(posts.toList()).last().content

    private val first = post("1", Paragraph.ImageInfo("https://h/b/thumb/1s.jpg", "https://h/b/src/1.jpg"), Text("あ"))

    @Test
    fun matchesTheNearestEarlierLine() {
        assertEquals(listOf(ReplyTo("2"), Quote(">あ")), resolveLast(first, post("2", Text("あ")), post("3", Quote(">あ"))))
    }

    @Test
    fun nestedQuoteTargetsThePostThatQuoted() {
        assertEquals(listOf(ReplyTo("2"), Quote(">>あ")), resolveLast(first, post("2", Quote(">あ")), post("3", Quote(">>あ"))))
    }

    @Test
    fun matchesPostNumberAndFileName() {
        assertEquals(listOf(ReplyTo("1"), Quote(">No.1")), resolveLast(first, post("2", Quote(">No.1"))))
        assertEquals(listOf(ReplyTo("1"), Quote("> 1.jpg")), resolveLast(first, post("2", Quote("> 1.jpg"))))
    }

    @Test
    fun unmatchedQuoteStaysPlain() {
        assertEquals(listOf(Quote(">無此行"), Quote(">No.99")), resolveLast(first, post("2", Quote(">無此行"), Quote(">No.99"))))
        assertEquals(listOf(Quote(">い"), Text("い")), resolveLast(first, post("2", Quote(">い"), Text("い"))))
    }

    @Test
    fun oneReplyMarkerPerTarget() {
        assertEquals(
            listOf(ReplyTo("1"), Quote(">あ"), Quote(">No.1")),
            resolveLast(first, post("2", Quote(">あ"), Quote(">No.1"))),
        )
    }
}
