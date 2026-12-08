package com.twkevinzhang.newshub.extension.nmbxd

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class NmbxdSourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        NmbxdSource(), "com.twkevinzhang.newshub.extension.nmbxd", "X岛", "zh-CN", 3, ImageQuality.THUMBNAIL, ImageQuality.ORIGINAL,
    )
}
