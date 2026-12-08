package com.twkevinzhang.newshub.extension.nagatoyuki

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class NagatoyukiSourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        NagatoyukiSource(), "com.twkevinzhang.nagatoyuki", "Nagatoyuki", "zh-TW", 5, ImageQuality.ORIGINAL, ImageQuality.ORIGINAL,
    )
}
