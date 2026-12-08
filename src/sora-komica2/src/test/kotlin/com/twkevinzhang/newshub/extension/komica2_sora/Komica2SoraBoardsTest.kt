package com.twkevinzhang.newshub.extension.sora.komica2

import org.junit.Assert.assertEquals
import org.junit.Test
import com.twkevinzhang.newshub.extension.sora.komica2.model.Komica2SoraBoards

class Komica2SoraBoardsTest {
    @Test
    fun `catalog preserves the previously supported boards and order`() {
        assertEquals(
            listOf(
                Triple("二次裡A避難版", "https://2cat.uk/~chatura/pixmicat.php", "com.twkevinzhang.komica2.sora"),
                Triple("三次裡避難版", "https://2cat.uk/~realura/pixmicat.php", "com.twkevinzhang.komica2.sora"),
                Triple("高解析裡", "https://2cat.org/hiso/pixmicat.php", "com.twkevinzhang.komica2.sora"),
            ),
            Komica2SoraBoards.all.map { Triple(it.name, it.url, it.sourceId) },
        )
    }
}
