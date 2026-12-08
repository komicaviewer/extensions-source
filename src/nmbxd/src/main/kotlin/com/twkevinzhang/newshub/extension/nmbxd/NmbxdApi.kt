package com.twkevinzhang.newshub.extension.nmbxd

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.gildor.coroutines.okhttp.await
import com.twkevinzhang.extension_api.AuthenticationRequiredException
import java.io.IOException
import java.lang.reflect.Type

/** Read-only client for X岛's public `/Api/` endpoints. */
internal class NmbxdApi(
    private val client: OkHttpClient,
    private val baseUrl: HttpUrl = NmbxdUrls.BASE,
    private val gson: Gson = Gson(),
) {
    suspend fun forumGroups(): List<NmbForumGroup> = get("getForumList", emptyMap(), FORUM_GROUPS)
    suspend fun timelines(): List<NmbTimeline> = get("getTimelineList", emptyMap(), TIMELINES)

    suspend fun forumPage(fid: Int, page: Int): List<NmbPost> =
        get("showf", mapOf("id" to fid.toString(), "page" to page.toString()), POSTS)

    suspend fun timelinePage(id: Int, page: Int): List<NmbPost> =
        get("timeline", mapOf("id" to id.toString(), "page" to page.toString()), POSTS)

    suspend fun thread(tid: Long, page: Int): NmbPost =
        get("thread", mapOf("id" to tid.toString(), "page" to page.toString()), NmbPost::class.java)

    suspend fun ref(id: Long): NmbPost = get("ref", mapOf("id" to id.toString()), NmbPost::class.java)

    private suspend fun <T> get(endpoint: String, query: Map<String, String>, type: Type): T {
        val url = baseUrl.newBuilder().addPathSegment("Api").addPathSegment(endpoint).apply {
            query.forEach { (name, value) -> addQueryParameter(name, value) }
        }.build()
        val body = withContext(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).get().build()).await().use { response ->
                if (response.code == 401 || response.code == 403) {
                    throw AuthenticationRequiredException("X岛 login is required (HTTP ${response.code})")
                }
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}: $url")
                response.body?.string().orEmpty()
            }
        }
        val json = try {
            JsonParser.parseString(body)
        } catch (error: JsonSyntaxException) {
            throw IOException("Invalid X岛 JSON: $endpoint", error)
        }
        // Missing threads and forums answer with a bare JSON string such as "该串不存在".
        if (json.isJsonPrimitive && json.asJsonPrimitive.isString) throw IOException(json.asString)
        json.throwIfFailure()
        return try {
            gson.fromJson<T>(json, type) ?: throw IOException("Empty X岛 response: $endpoint")
        } catch (error: JsonSyntaxException) {
            throw IOException("Unexpected X岛 JSON: $endpoint", error)
        }
    }

    /** Failures arrive as HTTP 200 `{"success":false,"error":"..."}`. */
    private fun JsonElement.throwIfFailure() {
        if (!isJsonObject || !asJsonObject.has("success")) return
        val failure = gson.fromJson(this, NmbError::class.java)
        if (failure.success != false) return
        val message = failure.error ?: "X岛 request failed"
        if (LOGIN_MARKERS.any(message::contains)) throw AuthenticationRequiredException(message)
        throw IOException(message)
    }

    private companion object {
        val LOGIN_MARKERS = listOf("登入", "登录", "饼干")
        val FORUM_GROUPS: Type = object : TypeToken<List<NmbForumGroup>>() {}.type
        val TIMELINES: Type = object : TypeToken<List<NmbTimeline>>() {}.type
        val POSTS: Type = object : TypeToken<List<NmbPost>>() {}.type
    }
}
