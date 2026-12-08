package com.twkevinzhang.newshub.extension.sora.komica.request

import okhttp3.HttpUrl
import okhttp3.Request
import com.twkevinzhang.newshub.extension.sora.komica.removeFilename

internal class SoraThreadSummariesRequestParser {
    private lateinit var req: Request

    fun req(req: Request): SoraThreadSummariesRequestParser {
        this.req = req
        return this
    }

    fun baseUrl(): HttpUrl {
        return req.url.newBuilder()
            .removeFilename()
            .removeAllQueryParameters("page_num")
            .removeAllQueryParameters("c")
            .build()
    }
}