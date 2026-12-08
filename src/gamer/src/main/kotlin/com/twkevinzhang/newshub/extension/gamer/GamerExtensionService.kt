package com.twkevinzhang.newshub.extension.gamer

import com.twkevinzhang.extension_api.IsolatedSourceService
import com.twkevinzhang.extension_api.Source

class GamerExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::GamerSource)
}
