package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.model.Paragraph
import java.nio.charset.Charset
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import org.jsoup.select.NodeTraversor

private val FUTABA_CHARSET: Charset = Charset.forName("windows-31j")

internal val ALLOWED_HOSTS: Set<String> =
    listOf("cgi", "dat", "dec", "img", "jun", "may", "nov", "www", "zip")
        .mapTo(mutableSetOf()) { "$it.2chan.net" }

internal fun parseFutaba(bytes: ByteArray, url: String): Document =
    Jsoup.parse(String(bytes, FUTABA_CHARSET), url)

private val UNTITLED = setOf("無念", "無題")
private val BARE_URL = Regex("""https?://\S+""")

/* Each selector is anchored to the post's own element so a reply never lends data to its thread. */
internal fun Element.postTitle(): String? =
    selectFirst("> span.csb")?.text()?.trim()?.takeUnless { it.isEmpty() || it in UNTITLED }

internal fun Element.postAuthor(): String? = selectFirst("> span.cnm")?.text()?.trim()?.ifEmpty { null }

internal data class Attachment(val thumb: String, val raw: String)

internal fun Element.attachment(): Attachment? {
    val link = select("> a[href*=/src/]").firstOrNull { it.selectFirst("> img") != null } ?: return null
    return Attachment(link.selectFirst("> img")!!.absUrl("src"), link.absUrl("href"))
}

internal fun Element.textLines(): List<String> {
    val lines = mutableListOf(StringBuilder())
    NodeTraversor.traverse({ node, _ ->
        when {
            node is TextNode -> lines.last().append(node.wholeText.replace("\n", ""))
            node is Element && node.tagName() == "br" -> lines.add(StringBuilder())
        }
    }, this)
    return lines.map { it.toString().trim() }.filter { it.isNotEmpty() }
}

internal fun Element.paragraphs(): List<Paragraph> =
    selectFirst("> blockquote")?.textLines().orEmpty().map { line ->
        when {
            // The host draws its own ">" before a quote, so one level is dropped here.
            line.startsWith(">") -> Paragraph.Quote(line.removePrefix(">").trim())
            BARE_URL.matches(line) -> Paragraph.Link(line)
            else -> Paragraph.Text(line)
        }
    }

private val POSTED_AT = Regex("""(\d{2})/(\d{2})/(\d{2})\(.\)(\d{2}):(\d{2}):(\d{2})""")
private val SITE_ZONE = ZoneOffset.ofHours(9)

internal fun Element.postedAt(): Long? {
    val match = POSTED_AT.find(selectFirst("> span.cnw")?.text().orEmpty()) ?: return null
    val (year, month, day, hour, minute, second) = match.destructured
    return LocalDateTime.of(2000 + year.toInt(), month.toInt(), day.toInt(), hour.toInt(), minute.toInt(), second.toInt())
        .toInstant(SITE_ZONE).toEpochMilli()
}
