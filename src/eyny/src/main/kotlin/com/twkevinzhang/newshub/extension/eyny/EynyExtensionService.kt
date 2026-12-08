package com.twkevinzhang.newshub.extension.eyny

import com.twkevinzhang.extension_api.IsolatedSourceService
import com.twkevinzhang.extension_api.Source

class EynyExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::EynySource)
}
