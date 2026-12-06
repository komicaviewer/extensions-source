package tw.kevinzhang.newshub.extension.nmbxd

import org.junit.Test
import tw.kevinzhang.extension_api.ImageQuality
import tw.kevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class NmbxdSourceContractTest {
    @Test fun `protocol v4 descriptor fields stay stable`() = assertSourceDescriptorContract(
        NmbxdSource(), "tw.kevinzhang.newshub.extension.nmbxd", "X岛", "zh-CN", 2, ImageQuality.THUMBNAIL, ImageQuality.ORIGINAL,
    )
}
