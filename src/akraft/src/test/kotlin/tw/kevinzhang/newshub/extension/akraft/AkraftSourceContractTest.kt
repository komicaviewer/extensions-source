package tw.kevinzhang.newshub.extension.akraft

import org.junit.Test
import tw.kevinzhang.extension_api.ImageQuality
import tw.kevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class AkraftSourceContractTest {
    @Test fun `protocol v4 descriptor fields stay stable`() = assertSourceDescriptorContract(
        AkraftSource(), "tw.kevinzhang.akraft", "Akraft", "zh-TW", 4, ImageQuality.ORIGINAL, ImageQuality.ORIGINAL,
    )
}
