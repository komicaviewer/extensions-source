package com.twkevinzhang.newshub.extension.fivech

import com.twkevinzhang.extension_api.IsolatedSourceService
import com.twkevinzhang.extension_api.Source

class FivechExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::FivechSource)
}
