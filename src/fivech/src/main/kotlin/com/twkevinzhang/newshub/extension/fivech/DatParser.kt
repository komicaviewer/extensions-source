package com.twkevinzhang.newshub.extension.fivech

import com.twkevinzhang.extension_api.model.Paragraph
import com.twkevinzhang.extension_api.model.Post
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.jsoup.Jsoup
import org.jsoup.parser.Parser

internal data class DatThread(val title: String?, val posts: List<Post>)

private val BR = Regex("""\s*<br\s*/?>\s*""", RegexOption.IGNORE_CASE)
private val POSTED_AT = Regex("""(\d{4})/(\d{2})/(\d{2})\([^)]*\)\s*(\d{2}):(\d{2}):(\d{2})(?:\.(\d{1,3}))?""")
private val POSTER_ID = Regex("""ID:[^\s<]+""")
private val ANCHOR = Regex(""">>(\d{1,4})(?:-\d{1,4})?""")
private val LEADING_ANCHORS = Regex("""^(?:>>\d{1,4}(?:-\d{1,4})?[\s,、]*)+""")
// "ttp://" is the customary way to post a link that older readers do not linkify.
private val URL = Regex("""(?:h?ttps?)://[\x21-\x7e]+""")
private val IMAGE_PATH = Regex(""".*\.(jpe?g|png|gif|webp)(\?.*)?""", RegexOption.IGNORE_CASE)
private val YOUTUBE = Regex("""https://(www\.|m\.)?(youtube\.com/(watch|shorts|live)|youtu\.be/).*""")
private val SITE_ZONE = ZoneOffset.ofHours(9)

internal object DatParser {
    /** One post per line: name<>mail<>date and ID<>body<>title (first line only). */
    fun parse(dat: String): DatThread {
        val lines = dat.split('\n').filter { it.isNotBlank() }.map { it.split("<>") }
        check(lines.isNotEmpty() && lines.first().size >= 5) { "5ch dat has an unexpected layout" }
        val posts = lines.mapIndexed { index, fields ->
            val date = fields.getOrElse(2) { "" }
            Post(
                id = (index + 1).toString(),
                author = listOfNotNull(
                    plain(fields.first()).ifEmpty { null },
                    POSTER_ID.find(date)?.value,
                ).joinToString(" ").ifEmpty { null },
                createdAt = postedAt(date),
                thumbnail = null,
                content = paragraphs(fields.getOrElse(3) { "" }, index + 1, lines.size),
                comments = emptyList(),
            )
        }
        return DatThread(Parser.unescapeEntities(lines.first()[4].trim(), false).ifEmpty { null }, posts)
    }

    private fun plain(html: String): String = Jsoup.parseBodyFragment(html).text().trim()

    private fun postedAt(text: String): Long? {
        val match = POSTED_AT.find(text) ?: return null
        val (year, month, day, hour, minute, second, fraction) = match.destructured
        return LocalDateTime.of(
            year.toInt(), month.toInt(), day.toInt(), hour.toInt(), minute.toInt(), second.toInt(),
            fraction.padEnd(3, '0').toInt() * 1_000_000,
        ).toInstant(SITE_ZONE).toEpochMilli()
    }

    private fun paragraphs(body: String, number: Int, count: Int): List<Paragraph> {
        val targets = HashSet<Int>()
        return body.split(BR).flatMap { html ->
            var line = plain(html)
            val result = mutableListOf<Paragraph>()
            ANCHOR.findAll(line).map { it.groupValues[1].toInt() }
                .filter { it in 1..count && it != number && targets.add(it) }
                .forEach { result += Paragraph.ReplyTo(it.toString()) }
            val leading = LEADING_ANCHORS.find(line)?.value.orEmpty()
            // An anchor to a post that does not exist stays visible as text.
            if (ANCHOR.findAll(leading).all { it.groupValues[1].toInt() in 1..count }) {
                line = line.removePrefix(leading)
            }
            val urls = URL.findAll(line).toList()
            when {
                line.isEmpty() -> Unit
                urls.size == 1 && urls[0].value == line -> result += linkParagraph(line)
                else -> {
                    result += if (line.startsWith(">") && !line.startsWith(">>")) {
                        Paragraph.Quote(line.removePrefix(">").trim())
                    } else {
                        Paragraph.Text(line)
                    }
                    result += urls.map { linkParagraph(it.value) }.filterNot { it is Paragraph.Link }
                }
            }
            result
        }
    }

    private fun linkParagraph(raw: String): Paragraph {
        val url = "https://" + raw.substringAfter("://")
        return when {
            YOUTUBE.matches(url) -> Paragraph.VideoInfo(url, Paragraph.VideoInfo.Site.YOUTUBE)
            IMAGE_PATH.matches(url) -> Paragraph.ImageInfo(null, url)
            else -> Paragraph.Link(url)
        }
    }
}
