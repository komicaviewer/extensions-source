package com.twkevinzhang.newshub.extension.twocat.komica2.model

import com.twkevinzhang.extension_api.model.Board

/** A board reachable only through a 2cat.uk session bound to [slug]; [expectedTitle] proves the binding. */
internal data class TwocatGatedBoard(val slug: String, val expectedTitle: String)

internal object Komica2TwocatBoards {
    const val SOURCE_ID = "com.twkevinzhang.komica2.twocat"

    private val gatedByUrl = linkedMapOf(
        "https://2cat.org/~hanime/" to TwocatGatedBoard("hanime", "動畫裏"),
        "https://2cat.org/~toy/" to TwocatGatedBoard("toy", "玩具裏"),
        "https://2cat.org/~futa/" to TwocatGatedBoard("futa", "偽娘裏"),
        "https://2cat.org/~know/" to TwocatGatedBoard("know", "裏知識"),
        "https://2cat.org/~gifura/" to TwocatGatedBoard("gifura", "短片裏"),
    )

    val all: List<Board> = listOf(
        Board(SOURCE_ID, "https://2cat.org/touhoux/pixmicat.php", "東方裡"),
        Board(SOURCE_ID, "https://2cat.org/~hanime/", "動畫裡"),
        Board(SOURCE_ID, "https://2cat.org/~toy/", "成人玩具"),
        // Served only on the www host (bare 2cat.org returns 404); the directory index ignores page_num.
        Board(SOURCE_ID, "https://www.2cat.org/~toy2/pixmicat.php", "成人玩具-前列腺"),
        Board(SOURCE_ID, "https://2cat.org/~futa/", "偽娘裡"),
        Board(SOURCE_ID, "https://2cat.org/~know/", "知識裡"),
        Board(SOURCE_ID, "https://2cat.org/hiso/pixmicat.php", "高解析裡"),
        Board(SOURCE_ID, "https://2cat.org/~gifura/", "GIF裡"),
    )

    /** 2cat.org and www.2cat.org share Pixmicat's zero-based paging and the komica2 Referer. */
    fun isTwocatHost(host: String?): Boolean = host == "2cat.org" || host == "www.2cat.org"

    /** touhoux moved to its own board software that pages with `page`; the others keep `page_num`. Both are zero-based. */
    fun pageParameter(boardPath: String): String = if (boardPath.startsWith("/touhoux/")) "page" else "page_num"

    fun gated(boardUrl: String): TwocatGatedBoard? = gatedByUrl[boardUrl]
}
