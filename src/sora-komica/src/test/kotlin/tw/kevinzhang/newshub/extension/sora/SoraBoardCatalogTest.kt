package tw.kevinzhang.newshub.extension.sora.komica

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
                "四格" to "https://gaia.komica1.org/42/pixmicat.php",
                "女性角色" to "https://gaia.komica1.org/19/pixmicat.php",
                "男性角色" to "https://gaia.komica1.org/38/pixmicat.php",
                "新番實況" to "https://gaia.komica1.org/78/pixmicat.php",
                "歡樂惡搞" to "https://iris.komica1.org/12/pixmicat.php",
                "GIF" to "https://iris.komica1.org/23/pixmicat.php",
                "政治" to "https://iris.komica1.org/67/pixmicat.php",
                "模型" to "https://gaia.komica1.org/09/pixmicat.php",
                "蘿蔔" to "https://gaia.komica1.org/15/pixmicat.php",
                "鋼普拉" to "https://iris.komica1.org/61/pixmicat.php",
                "軍武" to "https://gaia.komica1.org/17/pixmicat.php",
                "特攝" to "https://gaia.komica1.org/13/pixmicat.php",
                "Vtuber" to "https://gaia.komica1.org/74/pixmicat.php",
                "奇幻/科幻" to "https://gaia.komica1.org/60/pixmicat.php",
                "掛圖" to "https://iris.komica1.org/64/pixmicat.php",
                "小說" to "https://iris.komica1.org/35/pixmicat.php",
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
