package com.twkevinzhang.newshub.extension.mobile01

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class Mobile01SourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        Mobile01Source(), "com.twkevinzhang.mobile01", "Mobile01", "zh-TW", 7, ImageQuality.THUMBNAIL, ImageQuality.THUMBNAIL,
    )
}
