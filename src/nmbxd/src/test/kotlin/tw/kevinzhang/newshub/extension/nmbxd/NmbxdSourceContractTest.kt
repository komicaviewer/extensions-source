package tw.kevinzhang.newshub.extension.nmbxd

import org.junit.Test
import tw.kevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class NmbxdSourceContractTest {
    @Test fun `protocol v2 descriptor fields stay stable`() = assertSourceDescriptorContract(
        NmbxdSource(), "tw.kevinzhang.newshub.extension.nmbxd", "X岛", "zh-CN", 2, false,
    )
}
