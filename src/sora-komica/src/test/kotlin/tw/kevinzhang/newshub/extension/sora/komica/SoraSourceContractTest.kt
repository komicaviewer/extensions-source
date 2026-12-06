package tw.kevinzhang.newshub.extension.sora.komica

import org.junit.Test
import tw.kevinzhang.extension_api.ImageQuality
import tw.kevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class SoraSourceContractTest {
    @Test fun `protocol v4 descriptor fields stay stable`() = assertSourceDescriptorContract(
        SoraSource(), "tw.kevinzhang.komica.sora", "Sora", "zh-TW", 9, ImageQuality.ORIGINAL, ImageQuality.ORIGINAL,
    )
}
