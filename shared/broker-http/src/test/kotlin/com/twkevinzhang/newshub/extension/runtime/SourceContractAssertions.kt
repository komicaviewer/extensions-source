package com.twkevinzhang.newshub.extension.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import com.twkevinzhang.extension_api.ImageQuality
import com.twkevinzhang.extension_api.Source

/** Locks every value that protocol v5 exposes through the runtime descriptor. */
fun assertSourceDescriptorContract(
    source: Source,
    id: String,
    name: String,
    language: String,
    version: Int,
    defaultTimelineImage: ImageQuality,
    defaultDetailImage: ImageQuality,
) {
    assertEquals(id, source.id)
    assertEquals(name, source.name)
    assertEquals(language, source.language)
    assertEquals(version, source.version)
    assertNotNull(source.iconUrl)
    assertEquals(defaultTimelineImage, source.defaultTimelineImage)
    assertEquals(defaultDetailImage, source.defaultDetailImage)
    assertFalse(source.needsLogin)
}
