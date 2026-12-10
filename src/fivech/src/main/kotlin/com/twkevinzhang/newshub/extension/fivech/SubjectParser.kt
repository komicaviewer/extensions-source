package com.twkevinzhang.newshub.extension.fivech

import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.extension_api.model.ThreadSummary
import java.net.URI
import org.jsoup.parser.Parser

private val LINE = Regex("""(\d+)\.dat<>(.*?)\s*\((\d+)\)\s*""")

/** The read.cgi page is both the thread's identity and its public web address. */
internal fun threadUrl(board: Board, key: String): String {
    val uri = URI(board.url)
    return "https://${uri.host}/test/read.cgi/${uri.path.trim('/')}/$key/"
}

internal object SubjectParser {
    /** createdAt stays null: the host re-sorts by it, which would destroy the site's bump order. */
    fun parse(text: String, board: Board, sourceId: String): List<ThreadSummary> =
        text.lineSequence().mapNotNull(LINE::matchEntire).map { match ->
            val (key, title, count) = match.destructured
            val replies = (count.toInt() - 1).coerceAtLeast(0)
            ThreadSummary(
                sourceId = sourceId,
                boardUrl = board.url,
                id = threadUrl(board, key),
                title = Parser.unescapeEntities(title, false),
                author = null,
                createdAt = null,
                commentCount = replies,
                rawImage = null,
                thumbnail = null,
                previewContent = emptyList(),
                replyCount = replies.takeIf { it > 0 },
            )
        }.toList()
}
