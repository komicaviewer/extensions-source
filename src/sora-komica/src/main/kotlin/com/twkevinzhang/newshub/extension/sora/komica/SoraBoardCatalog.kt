package com.twkevinzhang.newshub.extension.sora.komica

import com.twkevinzhang.extension_api.model.Board

/**
 * Boards served by the Pixmicat/Sora implementation.
 *
 * The order matches the supported subset of the former shared Sora board list.
 * HTTP-only or permanently unavailable boards are deliberately omitted because
 * the Host will never grant plaintext request authority.
 */
internal object SoraBoardCatalog {
    const val SOURCE_ID = "com.twkevinzhang.komica.sora"

    val boards: List<Board> = listOf(
        // 連線板
        board("綜合", "https://gaia.komica1.org/00b/pixmicat.php"),
        // 已併入綜合板，只剩分類檢視
        board("新番捏他", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E6%96%B0%E7%95%AA%E6%8D%8F%E4%BB%96"),
        board("四格", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E5%9B%9B%E6%A0%BC"),
        board("女性角色", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E5%A5%B3%E6%80%A7%E8%A7%92%E8%89%B2"),
        board("男性角色", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E7%94%B7%E6%80%A7%E8%A7%92%E8%89%B2"),
        board("新番實況", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E6%96%B0%E7%95%AA%E5%AF%A6%E6%B3%81"),
        board("歡樂惡搞", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E6%AD%A1%E6%A8%82%E6%83%A1%E6%90%9E"),
        board("GIF", "https://gaia.komica1.org/00b/pixmicat2.php?c=GIF"),
        board("政治", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E6%94%BF%E6%B2%BB"),
        board("模型", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E6%A8%A1%E5%9E%8B"),
        board("蘿蔔", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E8%98%BF%E8%94%94"),
        board("鋼普拉", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E9%8B%BC%E6%99%AE%E6%8B%89"),
        board("軍武", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E8%BB%8D%E6%AD%A6"),
        board("特攝", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E7%89%B9%E6%94%9D"),
        board("Vtuber", "https://gaia.komica1.org/00b/pixmicat2.php?c=VTuber"),
        board("奇幻/科幻", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E5%A5%87%E5%B9%BB%E7%A7%91%E5%B9%BB"),
        board("掛圖", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E6%8E%9B%E5%9C%96"),
        board("小說", "https://gaia.komica1.org/00b/pixmicat2.php?c=%E5%B0%8F%E8%AA%AA"),

        // 專題板
        board("人外", "https://komica.dbfoxtw.me/jingai/pixmicat.php"),

        // 連線板
        board("螢幕攝", "https://pixmicat.alica.idv.tw/screenshot/index.php/pixmicat.php"),

        // 連線二板
        board("旅遊", "https://travel.voidfactory.com/pixmicat.php"),
        board("故事接龍", "https://storysol.boguspix.com/pixmicat.php"),

        // 遊戲
        board("獨立遊戲", "https://komica.dbfoxtw.me/indiegame/pixmicat.php"),
        board("遊戲設計", "https://komica.dbfoxtw.me/gameprogramming/pixmicat.php"),

        // 遊戲作品
        board("GTA", "https://fenrisulfr.org/gta/pixmicat.php"),
        board("World of Tanks", "https://fenrisulfr.org/wot/pixmicat.php"),
        board("戰地風雲", "https://fenrisulfr.org/battlefield/pixmicat.php"),
        board("戰爭雷霆", "https://fenrisulfr.org/war_thunder/pixmicat.php"),
        board("戰機世界", "https://fenrisulfr.org/wowp/pixmicat.php"),
        board("戰艦世界", "https://fenrisulfr.org/wows/pixmicat.php"),

        // 動漫作品
        board("Homestuck", "https://komica.dbfoxtw.me/homestuck/pixmicat.php"),

        // 製作公司
        board("KOEI", "https://www.karlsland.net/koei/pixmicat.php"),

        // 專題板
        board("御姊", "https://sister.boguspix.com/pixmicat.php"),
        board("機娘", "https://msgirls.boguspix.com/pixmicat.php"),
        board("巫女", "https://pixmicat.alica.idv.tw/miko/pixmicat.php"),
    )

    private fun board(name: String, url: String) = Board(
        sourceId = SOURCE_ID,
        url = url,
        name = name,
    )

    // 訂閱以看板網址保存，搬家的看板要讓舊網址繼續可用
    private val movedBoards = mapOf(
        "https://gita.komica1.org/00b/pixmicat.php" to "綜合",
        "https://gaia.komica1.org/79/pixmicat.php" to "新番捏他",
        "https://gaia.komica1.org/42/pixmicat.php" to "四格",
        "https://gaia.komica1.org/19/pixmicat.php" to "女性角色",
        "https://gaia.komica1.org/38/pixmicat.php" to "男性角色",
        "https://gaia.komica1.org/78/pixmicat.php" to "新番實況",
        "https://iris.komica1.org/12/pixmicat.php" to "歡樂惡搞",
        "https://iris.komica1.org/23/pixmicat.php" to "GIF",
        "https://iris.komica1.org/67/pixmicat.php" to "政治",
        "https://gaia.komica1.org/09/pixmicat.php" to "模型",
        "https://gaia.komica1.org/15/pixmicat.php" to "蘿蔔",
        "https://iris.komica1.org/61/pixmicat.php" to "鋼普拉",
        "https://gaia.komica1.org/17/pixmicat.php" to "軍武",
        "https://gaia.komica1.org/13/pixmicat.php" to "特攝",
        "https://gaia.komica1.org/74/pixmicat.php" to "Vtuber",
        "https://gaia.komica1.org/60/pixmicat.php" to "奇幻/科幻",
        "https://iris.komica1.org/64/pixmicat.php" to "掛圖",
        "https://iris.komica1.org/35/pixmicat.php" to "小說",
    )

    fun findByUrl(url: String): Board {
        val movedName = movedBoards[url]
        return boards.first { it.url == url || it.name == movedName }
    }

    /** 綜合板換主機後討論串編號不變，已保存的討論串網址只需換主機。 */
    fun currentThreadUrl(url: String): String =
        if (url.startsWith("https://gita.komica1.org/00b/")) {
            url.replaceFirst("//gita.", "//gaia.")
        } else {
            url
        }
}
