package com.twkevinzhang.gamer_api.interactor

import com.twkevinzhang.gamer_api.request.RequestBuilder
import com.twkevinzhang.gamer_api.request.RequestBuilderImpl

class GetRequestBuilder {
    fun invoke(): RequestBuilder {
        return RequestBuilderImpl()
    }
}
