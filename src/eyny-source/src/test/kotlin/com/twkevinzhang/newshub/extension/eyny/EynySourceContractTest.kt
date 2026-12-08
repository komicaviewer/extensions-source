package com.twkevinzhang.newshub.extension.eyny

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class EynySourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        EynySource(), EynySource.SOURCE_ID, "EYNY 伊莉討論區", "zh-TW", 7, ImageQuality.THUMBNAIL, ImageQuality.THUMBNAIL,
    )
}
