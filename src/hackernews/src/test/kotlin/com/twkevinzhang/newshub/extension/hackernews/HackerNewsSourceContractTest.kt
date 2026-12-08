package com.twkevinzhang.newshub.extension.hackernews

import org.junit.Test
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.newshub.extension.runtime.assertSourceDescriptorContract

class HackerNewsSourceContractTest {
    @Test fun `protocol v5 descriptor fields stay stable`() = assertSourceDescriptorContract(
        HackerNewsSource(), "com.twkevinzhang.newshub.extension.hackernews", "Hacker News", "en", 3, ImageQuality.THUMBNAIL, ImageQuality.THUMBNAIL,
    )
}
