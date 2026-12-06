package tw.kevinzhang.newshub.extension.gamer

import org.junit.Test
import tw.kevinzhang.extension_api.ImageQuality
import tw.kevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class GamerSourceContractTest {
    @Test fun `protocol v4 descriptor fields stay stable`() = assertSourceDescriptorContract(
        GamerSource(), "tw.kevinzhang.newshub.extension.gamer", "Gamer 巴哈姆特", "zh-TW", 12, ImageQuality.THUMBNAIL, ImageQuality.THUMBNAIL,
    )
}
