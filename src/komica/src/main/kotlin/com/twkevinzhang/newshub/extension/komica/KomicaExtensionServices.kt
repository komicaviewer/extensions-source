package com.twkevinzhang.newshub.extension.komica

import com.twkevinzhang.extension_api.IsolatedSourceService
import com.twkevinzhang.extension_api.Source
import com.twkevinzhang.newshub.extension.akraft.AkraftSource
import com.twkevinzhang.newshub.extension.nagatoyuki.NagatoyukiSource
import com.twkevinzhang.newshub.extension.sora.komica.SoraSource
import com.twkevinzhang.newshub.extension.twocat.komica.TwocatSource
import com.twkevinzhang.newshub.extension.wtako.WtakoSource

class TwocatExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::TwocatSource)
}

class SoraExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::SoraSource)
}

class AkraftExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::AkraftSource)
}

class NagatoyukiExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::NagatoyukiSource)
}

class WtakoExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::WtakoSource)
}
