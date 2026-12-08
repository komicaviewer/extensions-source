package com.twkevinzhang.newshub.extension.twocat.komica

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class TwocatSourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        TwocatSource(), "com.twkevinzhang.komica.twocat", "Twocat", "zh-TW", 5, ImageQuality.THUMBNAIL, ImageQuality.ORIGINAL,
    )
}
