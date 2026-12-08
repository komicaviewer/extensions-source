package com.twkevinzhang.newshub.extension.sora.komica2

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class Komica2SoraSourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        Komica2SoraSource(), "com.twkevinzhang.komica2.sora", "Komica2 Sora", "zh-TW", 6, ImageQuality.THUMBNAIL, ImageQuality.ORIGINAL,
    )
}
