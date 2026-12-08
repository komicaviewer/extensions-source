package com.twkevinzhang.gamer_api.parser

import com.google.gson.Gson
import com.google.gson.JsonParser
import okhttp3.Request
import okhttp3.ResponseBody
import com.twkevinzhang.gamer_api.model.GComment
import com.twkevinzhang.gamer_api.model.GCommentPage
import com.twkevinzhang.gamer_api.request.RequestBuilder
import java.util.logging.Logger

private val logger = Logger.getLogger("CommentListParser")
private const val NEXT_CURSOR_KEY = "next_snC"

class CommentListParser(
    private val requestBuilder: RequestBuilder,
): Parser<GCommentPage> {
    override fun parse(body: ResponseBody, req: Request): GCommentPage {
        val root = JsonParser.parseString(body.string()).takeIf { it.isJsonObject }?.asJsonObject
            ?: return GCommentPage(emptyList(), 0L)
        val gson = Gson()
        val nextSnC = root.get(NEXT_CURSOR_KEY)?.takeIf { it.isJsonPrimitive }
            ?.asString?.toLongOrNull() ?: 0L
        val comments = root.entrySet().filter { it.key != NEXT_CURSOR_KEY }.mapNotNull { (key, value) ->
            try {
                gson.fromJson(value, CommentRes::class.java).toGComment()
            } catch (e: Exception) {
                logger.warning("parse: skipping comment key=$key — ${e.javaClass.simpleName}: ${e.message}")
                null
            }
        }
        return GCommentPage(comments, nextSnC)
    }

    private data class CommentRes(
        val bsn: String,
        val sn: String,
        val userid: String,
        val comment: String,
        val gp: String,
        val bp: String,
        val wtime: String,
        val mtime: String,
        val delreason: String,
        val state: String,
        val floor: Int,
        val type: String,
        val content: String,
        val snB: String,
        val time: String,
        val nick: String,
    )

    private fun CommentRes.toGComment(): GComment {
        return GComment(
            bsn = bsn,
            sn = sn,
            userId = userid,
            comment = comment,
            gp = gp,
            bp = bp,
            wtime = wtime,
            mtime = mtime,
            delreason = delreason,
            state = state,
            floor = floor,
            type = type,
            content = content,
            snB = snB,
            time = time,
            nick = nick,
        )
    }
}
