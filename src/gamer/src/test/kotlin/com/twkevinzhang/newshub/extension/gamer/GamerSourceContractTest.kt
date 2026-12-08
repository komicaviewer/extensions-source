package com.twkevinzhang.newshub.extension.gamer

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class GamerSourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        GamerSource(), "com.twkevinzhang.newshub.extension.gamer", "Gamer 巴哈姆特", "zh-TW", 13, ImageQuality.THUMBNAIL, ImageQuality.THUMBNAIL,
    )
}
