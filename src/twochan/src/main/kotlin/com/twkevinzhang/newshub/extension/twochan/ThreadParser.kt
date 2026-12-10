package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.model.Paragraph
import com.twkevinzhang.extension_api.model.Post
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

private val VIDEO_SUFFIXES = listOf(".mp4", ".webm")

internal object ThreadParser {
    /** posts[0] is the opening post; Futaba replies are flat, so none carries comments. */
    fun parse(doc: Document): List<Post> {
        val thread = checkNotNull(doc.selectFirst("div.thre")) { "2chan thread page contains no thread" }
        val replies = thread.select("> table td.rtd, > table > tbody > tr > td.rtd")
        return listOf(post(thread)) + replies.map(::post)
    }

    private fun post(element: Element): Post {
        val number = checkNotNull(element.selectFirst("> span.cno")?.text()?.removePrefix("No.")?.ifEmpty { null }) {
            "2chan post has no number"
        }
        val file = element.attachment()
        val media = file?.let {
            if (VIDEO_SUFFIXES.any { suffix -> it.raw.endsWith(suffix, ignoreCase = true) }) {
                Paragraph.VideoInfo(it.raw)
            } else {
                Paragraph.ImageInfo(it.thumb, it.raw)
            }
        }
        return Post(
            id = number,
            author = element.postAuthor(),
            createdAt = element.postedAt(),
            thumbnail = file?.thumb,
            content = listOfNotNull(media) + element.paragraphs(),
            comments = emptyList(),
        )
    }
}
