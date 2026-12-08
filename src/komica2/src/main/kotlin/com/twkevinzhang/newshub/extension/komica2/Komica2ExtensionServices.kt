package com.twkevinzhang.newshub.extension.komica2

import com.twkevinzhang.extension_api.IsolatedSourceService
import com.twkevinzhang.extension_api.Source
import com.twkevinzhang.newshub.extension.sora.komica2.Komica2SoraSource
import com.twkevinzhang.newshub.extension.twocat.komica2.Komica2TwocatSource
import com.twkevinzhang.newshub.extension.zawarudo.komica2.Komica2ZawarudoSource

class TwocatExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::Komica2TwocatSource)
}

class SoraExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::Komica2SoraSource)
}

class ZawarudoExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::Komica2ZawarudoSource)
}
