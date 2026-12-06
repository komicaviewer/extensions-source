package tw.kevinzhang.newshub.extension.sora.komica2

import org.junit.Test
import tw.kevinzhang.extension_api.ImageQuality
import tw.kevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class Komica2SoraSourceContractTest {
    @Test fun `protocol v4 descriptor fields stay stable`() = assertSourceDescriptorContract(
        Komica2SoraSource(), "tw.kevinzhang.komica2.sora", "Komica2 Sora", "zh-TW", 5, ImageQuality.THUMBNAIL, ImageQuality.ORIGINAL,
    )
}
