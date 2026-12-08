package com.twkevinzhang.newshub.extension.sora.komica

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.newshub.extension.sora.komica.parser.Parser
import com.twkevinzhang.newshub.extension.sora.komica.parser.ParsedPost
import com.twkevinzhang.newshub.extension.sora.komica.parser.UrlParser
import com.twkevinzhang.newshub.extension.sora.komica.request.ThreadRequestBuilder
import com.twkevinzhang.newshub.extension.sora.komica.request.ThreadSummariesRequestBuilder
import com.twkevinzhang.newshub.extension.sora.komica.parser.SoraPostHeadParser
import com.twkevinzhang.newshub.extension.sora.komica.parser.SoraPostParser
import com.twkevinzhang.newshub.extension.sora.komica.parser.SoraThreadParser
import com.twkevinzhang.newshub.extension.sora.komica.parser.SoraThreadSummariesParser
import com.twkevinzhang.newshub.extension.sora.komica.parser.SoraUrlParser
import com.twkevinzhang.newshub.extension.sora.komica.request.SoraThreadRequestBuilder
import com.twkevinzhang.newshub.extension.sora.komica.request.SoraThreadRequestParser
import com.twkevinzhang.newshub.extension.sora.komica.request.SoraThreadSummariesRequestBuilder
import com.twkevinzhang.newshub.extension.sora.komica.request.SoraThreadSummariesRequestParser

internal class SoraFactory {
    fun createUrlParser(): UrlParser = SoraUrlParser()

    fun createThreadParser(urlParser: UrlParser): Parser<List<ParsedPost>> =
        SoraThreadParser(
            SoraPostParser(urlParser, SoraPostHeadParser()),
            SoraThreadRequestParser(),
            SoraThreadRequestBuilder(),
        )

    fun createThreadSummariesParser(urlParser: UrlParser): Parser<List<ParsedPost>> =
        SoraThreadSummariesParser(
            SoraPostParser(urlParser, SoraPostHeadParser()),
            SoraThreadSummariesRequestParser(),
            SoraThreadRequestBuilder(),
        )

    fun createThreadSummariesRequestBuilder(board: Board): ThreadSummariesRequestBuilder =
        SoraThreadSummariesRequestBuilder().setUrl(board.url.toHttpUrl())

    fun createThreadRequestBuilder(url: HttpUrl): ThreadRequestBuilder =
        SoraThreadRequestBuilder().setUrl(url)
}
