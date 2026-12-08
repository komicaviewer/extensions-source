package com.twkevinzhang.newshub.extension.nmbxd

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import com.twkevinzhang.extension_api.model.Paragraph
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/** Converts X岛's small HTML subset (br, font, span, a, b, small) into host paragraphs. */
internal object NmbxdContentParser {
    private val leadingReply = Regex("""^>>No\.(\d+)\s*""")
    private val timePattern = Regex("""^(\d{4}-\d{2}-\d{2})(?:\([^)]*\)|\s+)(\d{2}:\d{2}:\d{2})$""")
    private val timeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val siteZone = ZoneId.of("Asia/Shanghai")

    fun parse(html: String): List<Paragraph> {
        val builder = ParagraphBuilder()
        Jsoup.parseBodyFragment(html).body().childNodes().forEach { builder.visit(it) }
        builder.flush()
        return builder.paragraphs
    }

    fun plainText(html: String?): String? =
        html?.let { Jsoup.parseBodyFragment(it).text().trim() }?.takeIf(String::isNotEmpty)

    /** Parses `2022-10-16(日)23:14:27`, which X岛 renders in China Standard Time. */
    fun parseTime(now: String?): Long? {
        val match = now?.trim()?.let(timePattern::matchEntire) ?: return null
        return try {
            LocalDateTime.parse("${match.groupValues[1]} ${match.groupValues[2]}", timeFormat)
                .atZone(siteZone).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private class ParagraphBuilder {
        val paragraphs = mutableListOf<Paragraph>()
        private val line = StringBuilder()

        fun visit(node: Node) {
            when {
                node is TextNode -> node.wholeText.split('\n').forEachIndexed { index, part ->
                    if (index > 0) flush()
                    line.append(part.replace('\r', ' '))
                }
                node is Element && node.normalName() == "br" -> flush()
                node is Element && node.normalName() == "a" -> {
                    flush()
                    node.attr("href").trim().takeIf(String::isNotEmpty)?.let { paragraphs += Paragraph.Link(it) }
                }
                else -> node.childNodes().forEach(::visit)
            }
        }

        fun flush() {
            // Leading spaces are kept: ASCII art (AA) depends on them for alignment.
            var text = line.toString().trimEnd()
            line.clear()
            while (true) {
                val reply = leadingReply.find(text.trimStart()) ?: break
                paragraphs += Paragraph.ReplyTo(reply.groupValues[1])
                text = text.trimStart().substring(reply.range.last + 1).trim()
            }
            if (text.isNotBlank()) paragraphs += Paragraph.Text(text)
        }
    }
}
