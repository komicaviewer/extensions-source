package com.twkevinzhang.newshub.extension.nmbxd

import com.twkevinzhang.extension_api.IsolatedSourceService
import com.twkevinzhang.extension_api.Source

class NmbxdExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::NmbxdSource)
}
