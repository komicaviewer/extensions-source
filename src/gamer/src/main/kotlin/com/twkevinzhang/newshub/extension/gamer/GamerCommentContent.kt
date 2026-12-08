package com.twkevinzhang.newshub.extension.gamer

import com.twkevinzhang.extension_api.model.Paragraph

/** Bahamut prefixes a reply with `#B<floor>:<comment sn>#`. */
private val REPLY_TAG = Regex("""#B(\d+):(\d+)#""")
private val URL = Regex("""https?://\S+""")
private val IMAGE_PATH = Regex("""\.(jpe?g|png|gif|webp)$""", RegexOption.IGNORE_CASE)

/**
 * Bahamut comments are plain text; stickers and uploads arrive as bare image URLs.
 * Image URLs become images in reading order, and reply tags read like the official app.
 */
internal fun commentParagraphs(content: String, nickBySn: Map<String, String>): List<Paragraph> {
    val text = REPLY_TAG.replace(content) { match ->
        val (floor, sn) = match.destructured
        nickBySn[sn]?.takeIf(String::isNotBlank)?.let { "B$floor($it)" } ?: "B$floor"
    }
    val paragraphs = mutableListOf<Paragraph>()
    var pending = StringBuilder()
    fun flushText() {
        pending.toString().trim().takeIf(String::isNotEmpty)?.let { paragraphs += Paragraph.Text(it) }
        pending = StringBuilder()
    }
    var cursor = 0
    URL.findAll(text).forEach { match ->
        if (!IMAGE_PATH.containsMatchIn(match.value.substringBefore('?').substringBefore('#'))) return@forEach
        pending.append(text, cursor, match.range.first)
        flushText()
        paragraphs += Paragraph.ImageInfo(raw = match.value)
        cursor = match.range.last + 1
    }
    pending.append(text, cursor, text.length)
    flushText()
    return paragraphs.ifEmpty { listOf(Paragraph.Text(content)) }
}
