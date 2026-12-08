package com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.request

import com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.request.ThreadRequestBuilder
import com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.request.ThreadSummariesRequestBuilder

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.newshub.extension.twocat.komica2.pixmicat.isZeroOrNull
import com.twkevinzhang.newshub.extension.twocat.komica2.model.Komica2TwocatBoards

internal class Komica2PixmicatThreadSummariesRequestBuilder : ThreadSummariesRequestBuilder {
    private lateinit var builder: HttpUrl.Builder
    private var boardUrl: HttpUrl? = null

    override fun setUrl(url: HttpUrl): Komica2PixmicatThreadSummariesRequestBuilder {
        builder = url.newBuilder()
        return this
    }

    fun setBoard(board: Board): Komica2PixmicatThreadSummariesRequestBuilder {
        boardUrl = board.url.toHttpUrl()
        return setUrl(boardUrl!!)
    }

    override fun setPage(page: Int?): Komica2PixmicatThreadSummariesRequestBuilder {
        val board = boardUrl
        if (board != null && Komica2TwocatBoards.isTwocatHost(board.host)) {
            val pageParameter = Komica2TwocatBoards.pageParameter(board.encodedPath)
            val requestUrl = board.newBuilder().apply {
                if (page == null || page <= 1) {
                    removeAllQueryParameters(pageParameter)
                } else {
                    setQueryParameter(pageParameter, (page - 1).toString())
                }
            }.build()
            return setUrl(requestUrl)
        }

        builder = builder.apply {
            if (page.isZeroOrNull() || page == 1) {
                removeAllQueryParameters("page_num")
            } else {
                setQueryParameter("page_num", page.toString())
            }
        }
        return this
    }

    override fun build(): Request {
        val req = Request.Builder().url(builder.build()).build()
        return if (Komica2TwocatBoards.isTwocatHost(req.url.host)) {
            req.newBuilder()
                .addHeader("Referer", "https://komica2.cc/mainmenu2022.html")
                .build()
        } else req
    }
}
