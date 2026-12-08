package com.twkevinzhang.newshub.extension.twocat.komica2

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class Komica2TwocatSourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        Komica2TwocatSource(), "com.twkevinzhang.komica2.twocat", "Komica2 Twocat", "zh-TW", 11, ImageQuality.THUMBNAIL, ImageQuality.ORIGINAL,
    )
}
