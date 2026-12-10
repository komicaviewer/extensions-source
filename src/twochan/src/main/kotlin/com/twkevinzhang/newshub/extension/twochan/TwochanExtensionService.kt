package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.extension_api.IsolatedSourceService
import com.twkevinzhang.extension_api.Source

class TwochanExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::TwochanSource)
}
