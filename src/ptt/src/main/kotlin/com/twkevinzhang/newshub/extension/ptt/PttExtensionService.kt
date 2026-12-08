package com.twkevinzhang.newshub.extension.ptt

import com.twkevinzhang.extension_api.IsolatedSourceService
import com.twkevinzhang.extension_api.Source

class PttExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::PttSource)
}
