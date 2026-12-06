package tw.kevinzhang.newshub.extension.twocat.komica

import org.junit.Test
import tw.kevinzhang.extension_api.ImageQuality
import tw.kevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class TwocatSourceContractTest {
    @Test fun `protocol v4 descriptor fields stay stable`() = assertSourceDescriptorContract(
        TwocatSource(), "tw.kevinzhang.komica.twocat", "Twocat", "zh-TW", 4, ImageQuality.THUMBNAIL, ImageQuality.ORIGINAL,
    )
}
