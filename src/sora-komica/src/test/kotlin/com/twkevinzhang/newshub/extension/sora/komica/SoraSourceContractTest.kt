package com.twkevinzhang.newshub.extension.sora.komica

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class SoraSourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        SoraSource(), "com.twkevinzhang.komica.sora", "Sora", "zh-TW", 10, ImageQuality.ORIGINAL, ImageQuality.ORIGINAL,
    )
}
