package com.twkevinzhang.newshub.extension.twocat.komica

import okhttp3.HttpUrl.Companion.toHttpUrl
import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.newshub.extension.twocat.komica.parser.Parser
import com.twkevinzhang.newshub.extension.twocat.komica.parser.ParsedPost
import com.twkevinzhang.newshub.extension.twocat.komica.parser.UrlParser
import com.twkevinzhang.newshub.extension.twocat.komica.request.ThreadRequestBuilder
import com.twkevinzhang.newshub.extension.twocat.komica.request.ThreadSummariesRequestBuilder
import com.twkevinzhang.newshub.extension.twocat.komica.parser.TwocatPostHeadParser
import com.twkevinzhang.newshub.extension.twocat.komica.parser.TwocatPostParser
import com.twkevinzhang.newshub.extension.twocat.komica.parser.TwocatThreadParser
import com.twkevinzhang.newshub.extension.twocat.komica.parser.TwocatThreadSummariesParser
import com.twkevinzhang.newshub.extension.twocat.komica.parser.TwocatUrlParser
import com.twkevinzhang.newshub.extension.twocat.komica.request.TwocatRequestBuilder

internal class TwocatFactory {
    fun createUrlParser(): UrlParser = TwocatUrlParser()

    fun createThreadParser(urlParser: UrlParser): Parser<List<ParsedPost>> =
        TwocatThreadParser(
            TwocatPostParser(urlParser, TwocatPostHeadParser(urlParser)),
            TwocatRequestBuilder(),
        )

    fun createThreadSummariesParser(urlParser: UrlParser): Parser<List<ParsedPost>> =
        TwocatThreadSummariesParser(
            TwocatPostParser(urlParser, TwocatPostHeadParser(urlParser)),
            TwocatRequestBuilder(),
        )

    fun createThreadSummariesRequestBuilder(board: Board): ThreadSummariesRequestBuilder =
        TwocatRequestBuilder(baseBoardUrl = board.url.toHttpUrl()).setUrl(board.url.toHttpUrl())

    fun createThreadRequestBuilder(): ThreadRequestBuilder = TwocatRequestBuilder()
}
