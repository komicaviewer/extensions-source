package com.twkevinzhang.newshub.extension.wtako

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class WtakoSourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        WtakoSource(), "com.twkevinzhang.wtako", "Wtako", "zh-TW", 5, ImageQuality.ORIGINAL, ImageQuality.ORIGINAL,
    )
}
