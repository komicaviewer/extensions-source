package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.extension_api.model.ThreadSummary
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

private val OMITTED = Regex("""(\d+)件省略""")
private val THREAD_NO = Regex("""res/(\d+)\.htm""")

internal object ThreadListParser {
    /** createdAt stays null: the host re-sorts by it, which would destroy the site's bump order. */
    fun parseIndex(doc: Document, board: Board, sourceId: String): List<ThreadSummary> {
        val threads = doc.select("div.thre")
        check(threads.isNotEmpty()) { "2chan index page contains no threads" }
        return threads.map { thread ->
            val image = thread.attachment()
            val omitted = thread.select("> font").firstNotNullOfOrNull { OMITTED.find(it.text()) }
                ?.groupValues?.get(1)?.toInt() ?: 0
            val replies = omitted + thread.select("> table td.rtd, > table > tbody > tr > td.rtd").size
            ThreadSummary(
                sourceId = sourceId,
                boardUrl = board.url,
                id = thread.attr("data-res"),
                title = thread.postTitle(),
                author = thread.postAuthor(),
                createdAt = null,
                commentCount = replies,
                thumbnail = image?.thumb,
                rawImage = image?.raw,
                previewContent = thread.paragraphs(),
                replyCount = replies.takeIf { it > 0 },
            )
        }
    }

    fun parseCatalog(doc: Document, board: Board, sourceId: String): List<ThreadSummary> {
        val table = checkNotNull(doc.selectFirst("table#cattable")) { "2chan catalog table is missing" }
        return table.select("td").mapNotNull { it.catalogEntry(board, sourceId) }
    }

    private fun Element.catalogEntry(board: Board, sourceId: String): ThreadSummary? {
        val link = selectFirst("> a[href]") ?: return null
        val no = THREAD_NO.find(link.attr("href"))?.groupValues?.get(1) ?: return null
        // Catalog icons are about 50px; the regular thumbnail shares the same file name.
        val thumb = link.selectFirst("img")?.absUrl("src")?.replace("/cat/", "/thumb/")
        val replies = selectFirst("> font")?.text()?.toIntOrNull() ?: 0
        return ThreadSummary(
            sourceId = sourceId,
            boardUrl = board.url,
            id = no,
            title = selectFirst("> small")?.text()?.ifBlank { null },
            author = null,
            createdAt = null,
            commentCount = replies,
            thumbnail = thumb,
            rawImage = thumb,
            previewContent = emptyList(),
            replyCount = replies.takeIf { it > 0 },
        )
    }
}
