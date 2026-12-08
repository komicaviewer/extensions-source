package com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.parser

import com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.parser.Parser
import com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.parser.ParsedPost
import com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.parser.ParsedPostBuilder
import com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.parser.PostHeadParser
import com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.parser.UrlParser

import okhttp3.HttpUrl
import okhttp3.Request
import okhttp3.ResponseBody
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import com.twkevinzhang.extension_api.model.Comment
import com.twkevinzhang.extension_api.model.Paragraph
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

private val TAIPEI = ZoneId.of("Asia/Taipei")
private val PUSH_STAMP = Regex("""\((\d{1,2})/(\d{1,2}) (\d{1,2}):(\d{2}) (\S+)\)""")

internal class PixmicatPostParser(
    private val urlParser: UrlParser,
    private val postHeadParser: PostHeadParser,
): Parser<ParsedPost> {
    private val builder = ParsedPostBuilder()

    override fun parse(res: ResponseBody, req: Request): ParsedPost {
        val source = Jsoup.parse(res.string())
        val httpUrl = req.url
        setDetail(source, httpUrl)
        setContent(source)
        setPicture(source, httpUrl.host)
        builder.setUrl(httpUrl.toString())
        val postId = urlParser.parsePostId(httpUrl)!!
        builder.setPostId(postId)
        val post = builder.build()
        return post.copy(comments = parsePushPosts(source, postId, post.createdAt))
    }

    private fun setDetail(source: Element, httpUrl: HttpUrl) {
        builder.setTitle(postHeadParser.parseTitle(source, httpUrl) ?: "")
            .setPoster(postHeadParser.parsePoster(source, httpUrl) ?: "")
            .setCreatedAt(postHeadParser.parseCreatedAt(source, httpUrl) ?: 0L)
    }

    private fun setContent(source: Element) {
        val list: MutableList<Paragraph> = ArrayList<Paragraph>()
        val parent = requireNotNull(source.selectFirst(".quote")) { "Missing .quote content" }
        for (child in parent.childNodes()) {
            if (child is TextNode) {
                val content = child.text()
                if (content.trim().isEmpty()) {
                    continue
                }
                list.add(Paragraph.Text(content))
            }
            if (child is Element) {
                if (child.tagName() == "br") {
                    list.add(Paragraph.Text(""))
                }
                if (child.`is`("span.resquote")) {
                    val qlink = child.selectFirst("a.qlink")
                    if (qlink != null) {
                        val replyTo = qlink.text()
                            .replace(">".toRegex(), "") // for sora.komica.org
                            .replace("No.", "") // for 2cat.komica.org
                        list.add(Paragraph.ReplyTo(replyTo))
                    } else {
                        val quote = child.ownText().replace(">".toRegex(), "")
                        list.add(Paragraph.Quote(quote))
                    }
                }
                if (child.`is`("a[href^=\"http://\"], a[href^=\"https://\"]")) {
                    list.add(Paragraph.Link(child.ownText()))
                }
            }
        }
        builder.setContent(list)
    }

    /**
     * 推文 (mod_pushpost) sit inside `.quote` as `表情 ＜內文　<font>(MM/DD HH:MM ID)</font>`.
     * The stamp has no year, so it starts from the post's year and rolls forward whenever a push
     * would otherwise predate the one before it (pushes are listed oldest first).
     */
    private fun parsePushPosts(source: Element, postId: String, postCreatedAt: Long): List<Comment> {
        var cursor = Instant.ofEpochMilli(postCreatedAt).atZone(TAIPEI).toLocalDateTime()
        return source.select(".quote div.push_par").mapIndexed { index, push ->
            val stamp = PUSH_STAMP.find(push.selectFirst("font")?.text().orEmpty())
            val text = push.clone().apply { select("font").remove() }.text().trim()
            val createdAt = stamp?.destructured?.let { (month, day, hour, minute, _) ->
                runCatching {
                    var at = LocalDateTime.of(cursor.year, month.toInt(), day.toInt(), hour.toInt(), minute.toInt())
                    if (at.isBefore(cursor)) at = at.plusYears(1)
                    cursor = at
                    at.atZone(TAIPEI).toInstant().toEpochMilli()
                }.getOrNull()
            }
            Comment(
                id = "$postId:push:$index",
                author = stamp?.groupValues?.get(5),
                createdAt = createdAt,
                content = listOf(Paragraph.Text(text)),
            )
        }
    }

    private fun setPicture(source: Element, host: String) {
        addScriptFilledPictures(source)
        source.select("a").forEach { link ->
            val href = link.attr("href")
            val img = link.selectFirst("img.img")

            if (img != null && href.isNotEmpty()) {
                if (href.isImageUrl()) {
                    val thumbnailUrl = img.attr("data-original").ifEmpty {
                        img.attr("src")
                    }

                    if (thumbnailUrl.isNotEmpty()) {
                        builder.addContent(
                            Paragraph.ImageInfo(
                                thumbnailUrl.normalizeUrl(),
                                href.normalizeUrl(),
                            )
                        )
                    } else {
                        builder.addContent(Paragraph.ImageInfo(null, href.normalizeUrl()))
                    }
                } else if (href.isVideoUrl()) {
                    builder.addContent(
                        Paragraph.VideoInfo(
                            href.normalizeUrl(),
                        )
                    )
                }
            }

        }
    }

    /**
     * Gated boards leave `href="#"` and a placeholder image for the site script to fill in, keeping
     * only the filename in `title`. The page itself is served under a decoy path, so the board slug
     * comes from the post's own report link. An image's original sits behind a viewer page, so its
     * thumbnail also stands in as the raw image; a video keeps its viewer page URL for the Source to
     * resolve.
     */
    private fun addScriptFilledPictures(source: Element) {
        val slug = source.selectFirst("a.report-btn[href^=/]")?.attr("href")?.split('/')?.get(1) ?: return
        source.select("a.imglink[href=#][title]").forEach { link ->
            val file = link.attr("title")
            val name = file.substringBeforeLast('.')
            if (name.isEmpty()) return@forEach
            if (file.isVideoUrl()) {
                builder.addContent(Paragraph.VideoInfo("https://img.2cat.uk/$slug/src/$file"))
            } else {
                val thumbnail = "https://img.2cat.uk/$slug/thumb/${name}s.jpg"
                builder.addContent(Paragraph.ImageInfo(thumbnail, thumbnail))
            }
        }
    }
}


/**
 * 如果找不到thread標籤，就是2cat.komica.org，要用 [installThreadTag] 改成標準綜合版樣式
 */
fun Element.installThreadTag(): Element {
    if (this.selectFirst("div.thread") != null) return this

    // 先建立快照，避免在移動節點時改變正在迭代的 live collection。
    var thread: Element? = null
    for (child in children().toList()) {
        when {
            child.hasClass("threadpost") -> {
                thread = appendElement("div").addClass("thread")
                thread.appendChild(child)
            }
            child.tagName() == "hr" -> thread = null
            thread != null -> thread.appendChild(child)
        }
    }
    return this
}

fun String.normalizeUrl(): String {
    return when {
        startsWith("//") -> "https:$this"
        startsWith("http://") || startsWith("https://") -> this
        else -> this
    }
}

fun String.isImageUrl(): Boolean {
    val imageExtensions = listOf(".jpg", ".jpeg", ".png", ".gif", ".webp", ".bmp")
    return imageExtensions.any { lowercase().contains(it) }
}

fun String.isVideoUrl(): Boolean {
    val videoExtensions = listOf(".mp4", ".webm")
    return videoExtensions.any { lowercase().contains(it) }
}
