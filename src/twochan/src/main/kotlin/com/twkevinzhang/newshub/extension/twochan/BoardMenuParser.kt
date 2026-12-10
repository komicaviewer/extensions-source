package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.model.Board
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document

internal object BoardMenuParser {
    fun parse(doc: Document, sourceId: String): List<Board> {
        val boards = doc.select("a[href$=/futaba.htm]").mapNotNull { link ->
            val url = link.absUrl("href").toHttpUrlOrNull() ?: return@mapNotNull null
            if (!url.isHttps || url.host !in ALLOWED_HOSTS || url.pathSegments.size != 2) return@mapNotNull null
            val dir = url.pathSegments[0]
            Board(
                sourceId = sourceId,
                url = "https://${url.host}/$dir/",
                name = link.text().ifBlank { dir },
                description = "${url.host.substringBefore('.')}/$dir",
            )
        }.distinctBy(Board::url)
        check(boards.isNotEmpty()) { "2chan board menu contains no boards" }
        return boards
    }
}
