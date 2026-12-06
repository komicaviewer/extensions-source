package tw.kevinzhang.newshub.extension.nagatoyuki

import org.junit.Test
import tw.kevinzhang.extension_api.ImageQuality
import tw.kevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class NagatoyukiSourceContractTest {
    @Test fun `protocol v4 descriptor fields stay stable`() = assertSourceDescriptorContract(
        NagatoyukiSource(), "tw.kevinzhang.nagatoyuki", "Nagatoyuki", "zh-TW", 4, ImageQuality.ORIGINAL, ImageQuality.ORIGINAL,
    )
}
