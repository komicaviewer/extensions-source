package com.twkevinzhang.newshub.extension.zawarudo.komica2

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class Komica2ZawarudoSourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        Komica2ZawarudoSource(), "com.twkevinzhang.komica2.zawarudo", "Komica2 Zawarudo", "zh-TW", 5, ImageQuality.ORIGINAL, ImageQuality.ORIGINAL,
    )
}
