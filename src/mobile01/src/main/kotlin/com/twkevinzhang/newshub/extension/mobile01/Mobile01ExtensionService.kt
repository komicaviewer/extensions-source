package com.twkevinzhang.newshub.extension.mobile01

import com.twkevinzhang.extension_api.IsolatedSourceService
import com.twkevinzhang.extension_api.Source

class Mobile01ExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::Mobile01Source)
}
