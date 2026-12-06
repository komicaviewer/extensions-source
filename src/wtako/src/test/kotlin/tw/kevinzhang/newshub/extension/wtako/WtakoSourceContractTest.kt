package tw.kevinzhang.newshub.extension.wtako

import org.junit.Test
import tw.kevinzhang.extension_api.ImageQuality
import tw.kevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class WtakoSourceContractTest {
    @Test fun `protocol v4 descriptor fields stay stable`() = assertSourceDescriptorContract(
        WtakoSource(), "tw.kevinzhang.wtako", "Wtako", "zh-TW", 4, ImageQuality.ORIGINAL, ImageQuality.ORIGINAL,
    )
}
