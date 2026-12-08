package com.twkevinzhang.newshub.extension.hackernews

import com.twkevinzhang.extension_api.IsolatedSourceService
import com.twkevinzhang.extension_api.Source

class HackerNewsExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::HackerNewsSource)
}
