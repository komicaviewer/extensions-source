package tw.kevinzhang.newshub.extension.twocat.komica2

import org.junit.Test
import tw.kevinzhang.extension_api.ImageQuality
import tw.kevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class Komica2TwocatSourceContractTest {
    @Test fun `protocol v4 descriptor fields stay stable`() = assertSourceDescriptorContract(
        Komica2TwocatSource(), "tw.kevinzhang.komica2.twocat", "Komica2 Twocat", "zh-TW", 10, ImageQuality.THUMBNAIL, ImageQuality.ORIGINAL,
    )
}
