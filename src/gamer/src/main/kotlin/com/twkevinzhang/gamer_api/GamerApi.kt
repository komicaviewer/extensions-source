package com.twkevinzhang.gamer_api

import okhttp3.OkHttpClient
import okhttp3.Request
import com.twkevinzhang.gamer_api.interactor.GetAllComment
import com.twkevinzhang.gamer_api.interactor.GetBoardPage
import com.twkevinzhang.gamer_api.interactor.GetRequestBuilder
import com.twkevinzhang.gamer_api.interactor.GetThread
import com.twkevinzhang.gamer_api.interactor.GetThreadSummaries
import com.twkevinzhang.gamer_api.model.GCommentPage
import com.twkevinzhang.gamer_api.model.GPost
import com.twkevinzhang.gamer_api.model.GThreadSummary

class GamerApi (
    private val client: OkHttpClient,
) {
    fun getRequestBuilder() =
        GetRequestBuilder().invoke()

    suspend fun getBoardPage(categoryCode: Int, page: Int) =
        GetBoardPage(client).invoke(categoryCode, page)

    suspend fun searchBoards(query: String, page: Int) =
        GetBoardPage(client).search(query, page)

    suspend fun getBoardDirectoryPage(categoryCode: Int, query: String, page: Int) =
        if (query.isBlank()) GetBoardPage(client).invokePage(categoryCode, page)
        else GetBoardPage(client).searchPage(query, page)

    suspend fun getThreadSummaries(req: Request): List<GThreadSummary> {
        return GetThreadSummaries(client).invoke(req)
    }

    suspend fun getThread(req: Request): List<GPost> {
        return GetThread(client).invoke(req)
    }

    suspend fun getCommentPage(req: Request): GCommentPage {
        return GetAllComment(client).invoke(req)
    }
}
