package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.model.Paragraph
import com.twkevinzhang.extension_api.model.Post

private val POST_NUMBER = Regex("""No\.(\d+)""")

/**
 * Futaba readers quote by copying a line rather than citing a number, while the host builds its
 * reply tree from [Paragraph.ReplyTo] only. Each quoted line is matched against earlier posts.
 */
internal object QuoteResolver {
    fun resolve(posts: List<Post>): List<Post> {
        val quotable = HashMap<String, String>() // line or file name -> latest post that has it
        val seen = HashSet<String>()
        return posts.map { post ->
            val targets = HashSet<String>()
            val content = post.content.flatMap { paragraph ->
                if (paragraph !is Paragraph.Quote) return@flatMap listOf(paragraph)
                val quoted = paragraph.content.trim()
                val number = POST_NUMBER.matchEntire(quoted)?.groupValues?.get(1)
                val target = if (number != null) number.takeIf { it in seen } else quotable[quoted]
                if (target != null && targets.add(target)) {
                    listOf(Paragraph.ReplyTo(target), paragraph)
                } else {
                    listOf(paragraph)
                }
            }
            // Indexed after resolving, so a post never answers itself.
            seen += post.id
            post.content.mapNotNull { it.quotableText() }.forEach { quotable[it] = post.id }
            post.copy(content = content)
        }
    }

    private fun Paragraph.quotableText(): String? = when (this) {
        is Paragraph.Text -> content.trim()
        is Paragraph.Quote -> ">${content.trim()}" // the line as the site showed it
        is Paragraph.Link -> content
        is Paragraph.ImageInfo -> raw.substringAfterLast('/')
        is Paragraph.VideoInfo -> url.substringAfterLast('/')
        else -> null
    }?.ifEmpty { null }
}
