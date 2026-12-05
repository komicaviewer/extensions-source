package tw.kevinzhang.newshub.extension.akraft

import org.junit.Test
import tw.kevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class AkraftSourceContractTest {
    @Test fun `protocol v3 descriptor fields stay stable`() = assertSourceDescriptorContract(
        AkraftSource(), "tw.kevinzhang.akraft", "Akraft", "zh-TW", 3, true,
    )
}
