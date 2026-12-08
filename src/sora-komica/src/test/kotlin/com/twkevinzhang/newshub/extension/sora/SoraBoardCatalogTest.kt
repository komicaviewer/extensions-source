package com.twkevinzhang.newshub.extension.sora.komica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoraBoardCatalogTest {

    @Test
    fun `catalog preserves supported Sora board identity and order`() {
        assertEquals(
            listOf(
                "綜合" to "https://gaia.komica1.org/00b/pixmicat.php",
                "新番捏他" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E6%96%B0%E7%95%AA%E6%8D%8F%E4%BB%96",
                "四格" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E5%9B%9B%E6%A0%BC",
                "女性角色" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E5%A5%B3%E6%80%A7%E8%A7%92%E8%89%B2",
                "男性角色" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E7%94%B7%E6%80%A7%E8%A7%92%E8%89%B2",
                "新番實況" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E6%96%B0%E7%95%AA%E5%AF%A6%E6%B3%81",
                "歡樂惡搞" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E6%AD%A1%E6%A8%82%E6%83%A1%E6%90%9E",
                "GIF" to "https://gaia.komica1.org/00b/pixmicat2.php?c=GIF",
                "政治" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E6%94%BF%E6%B2%BB",
                "模型" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E6%A8%A1%E5%9E%8B",
                "蘿蔔" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E8%98%BF%E8%94%94",
                "鋼普拉" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E9%8B%BC%E6%99%AE%E6%8B%89",
                "軍武" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E8%BB%8D%E6%AD%A6",
                "特攝" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E7%89%B9%E6%94%9D",
                "Vtuber" to "https://gaia.komica1.org/00b/pixmicat2.php?c=VTuber",
                "奇幻/科幻" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E5%A5%87%E5%B9%BB%E7%A7%91%E5%B9%BB",
                "掛圖" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E6%8E%9B%E5%9C%96",
                "小說" to "https://gaia.komica1.org/00b/pixmicat2.php?c=%E5%B0%8F%E8%AA%AA",
                "人外" to "https://komica.dbfoxtw.me/jingai/pixmicat.php",
                "螢幕攝" to "https://pixmicat.alica.idv.tw/screenshot/index.php/pixmicat.php",
                "旅遊" to "https://travel.voidfactory.com/pixmicat.php",
                "故事接龍" to "https://storysol.boguspix.com/pixmicat.php",
                "獨立遊戲" to "https://komica.dbfoxtw.me/indiegame/pixmicat.php",
                "遊戲設計" to "https://komica.dbfoxtw.me/gameprogramming/pixmicat.php",
                "GTA" to "https://fenrisulfr.org/gta/pixmicat.php",
                "World of Tanks" to "https://fenrisulfr.org/wot/pixmicat.php",
                "戰地風雲" to "https://fenrisulfr.org/battlefield/pixmicat.php",
                "戰爭雷霆" to "https://fenrisulfr.org/war_thunder/pixmicat.php",
                "戰機世界" to "https://fenrisulfr.org/wowp/pixmicat.php",
                "戰艦世界" to "https://fenrisulfr.org/wows/pixmicat.php",
                "Homestuck" to "https://komica.dbfoxtw.me/homestuck/pixmicat.php",
                "KOEI" to "https://www.karlsland.net/koei/pixmicat.php",
                "御姊" to "https://sister.boguspix.com/pixmicat.php",
                "機娘" to "https://msgirls.boguspix.com/pixmicat.php",
                "巫女" to "https://pixmicat.alica.idv.tw/miko/pixmicat.php",
            ),
            SoraBoardCatalog.boards.map { it.name to it.url },
        )
        assertEquals(
            setOf(SoraBoardCatalog.SOURCE_ID),
            SoraBoardCatalog.boards.map { it.sourceId }.toSet(),
        )
        assertTrue(SoraBoardCatalog.boards.all { it.url.startsWith("https://") })
        assertTrue(
            SoraBoardCatalog.boards.none {
                it.url.contains("acgspace.wsfun.com") || it.url.contains("gzone-anime.info")
            },
        )
    }

    @Test
    fun `subscriptions saved with a moved board url resolve to the current board`() {
        assertEquals(
            "https://gaia.komica1.org/00b/pixmicat.php",
            SoraBoardCatalog.findByUrl("https://gita.komica1.org/00b/pixmicat.php").url,
        )
        assertEquals(
            "新番捏他",
            SoraBoardCatalog.findByUrl("https://gaia.komica1.org/79/pixmicat.php").name,
        )
        assertEquals(
            "https://gaia.komica1.org/00b/pixmicat2.php?c=GIF",
            SoraBoardCatalog.findByUrl("https://iris.komica1.org/23/pixmicat.php").url,
        )
        assertEquals(
            "四格",
            SoraBoardCatalog.findByUrl("https://gaia.komica1.org/42/pixmicat.php").name,
        )
    }

    @Test
    fun `thread urls saved on the old 綜合 host move to the current host`() {
        assertEquals(
            "https://gaia.komica1.org/00b/pixmicat.php?res=31199820#r31199821",
            SoraBoardCatalog.currentThreadUrl(
                "https://gita.komica1.org/00b/pixmicat.php?res=31199820#r31199821",
            ),
        )
        val other = "https://gaia.komica1.org/42/pixmicat.php?res=1"
        assertEquals(other, SoraBoardCatalog.currentThreadUrl(other))
    }
}
