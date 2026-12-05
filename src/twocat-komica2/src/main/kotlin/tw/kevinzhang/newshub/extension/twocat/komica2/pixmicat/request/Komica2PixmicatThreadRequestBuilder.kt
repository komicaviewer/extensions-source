package tw.kevinzhang.newshub.extension.twocat.komica2.pixmicat.request

import tw.kevinzhang.newshub.extension.twocat.komica2.pixmicat.request.ThreadRequestBuilder
import tw.kevinzhang.newshub.extension.twocat.komica2.pixmicat.request.ThreadSummariesRequestBuilder

import okhttp3.Request
import tw.kevinzhang.newshub.extension.twocat.komica2.model.Komica2TwocatBoards


internal class Komica2PixmicatThreadRequestBuilder : PixmicatThreadRequestBuilder() {
    override fun build(): Request {
        val req = super.build()
        return if (Komica2TwocatBoards.isTwocatHost(req.url.host)) {
            req.newBuilder()
                .addHeader("Referer", "https://komica2.cc/mainmenu2022.html")
                .build()
        } else req
    }
}
