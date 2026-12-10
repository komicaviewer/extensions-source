package com.twkevinzhang.newshub.extension.fivech

import com.google.gson.JsonParser
import com.twkevinzhang.extension_api.model.Board

internal data class Category(val name: String, val boards: List<Board>)

private val BOARD_URL = Regex("""https://([a-z0-9.]+)/[A-Za-z0-9_]+/""")

internal object BoardMenuParser {
    fun parse(json: String, sourceId: String): List<Category> {
        val categories = JsonParser.parseString(json).asJsonObject.getAsJsonArray("menu_list").map { item ->
            val category = item.asJsonObject
            val boards = category.getAsJsonArray("category_content").mapNotNull { entry ->
                val board = entry.asJsonObject
                val url = board.get("url").asString
                // The menu also lists plain websites and servers the network policy cannot reach.
                val host = BOARD_URL.matchEntire(url)?.groupValues?.get(1)
                if (host !in ALLOWED_HOSTS) null else Board(sourceId, url, board.get("board_name").asString)
            }
            Category(category.get("category_name").asString, boards)
        }.filter { it.boards.isNotEmpty() }
        check(categories.isNotEmpty()) { "5ch board menu contains no boards" }
        return categories
    }
}
