package com.twkevinzhang.newshub.extension.akraft

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class AkraftSourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        AkraftSource(), "com.twkevinzhang.akraft", "Akraft", "zh-TW", 5, ImageQuality.ORIGINAL, ImageQuality.ORIGINAL,
    )
}
