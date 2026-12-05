package tw.kevinzhang.newshub.extension.nmbxd

import tw.kevinzhang.extension_api.IsolatedSourceService
import tw.kevinzhang.extension_api.Source

class NmbxdExtensionService : IsolatedSourceService() {
    override val source: Source by lazy(::NmbxdSource)
}
