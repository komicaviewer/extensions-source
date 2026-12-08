package com.twkevinzhang.gamer_api.interactor

import com.twkevinzhang.gamer_api.parser.UrlParser
import com.twkevinzhang.gamer_api.parser.UrlParserImpl

class GetUrlParser {
    fun invoke(): UrlParser {
        return UrlParserImpl()
    }
}
