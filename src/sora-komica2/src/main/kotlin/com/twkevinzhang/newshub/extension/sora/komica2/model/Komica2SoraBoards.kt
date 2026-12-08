package com.twkevinzhang.newshub.extension.sora.komica2.model

import com.twkevinzhang.extension_api.model.Board

/** Boards whose Sora-compatible pages are supported by this extension. */
internal object Komica2SoraBoards {
    const val SOURCE_ID = "com.twkevinzhang.komica2.sora"

    val all: List<Board> = listOf(
        // Komica2（Sora/Pixmicat 格式）
        Board(SOURCE_ID, "https://2cat.uk/~chatura/pixmicat.php", "二次裡A避難版"),
        Board(SOURCE_ID, "https://2cat.uk/~realura/pixmicat.php", "三次裡避難版"),
        Board(SOURCE_ID, "https://2cat.org/hiso/pixmicat.php", "高解析裡"),
    )
}
