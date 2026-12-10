package com.twkevinzhang.newshub.extension.twochan

import com.twkevinzhang.newshub.extension.runtime.asTestSourceRuntime
import java.nio.charset.Charset
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

val SJIS: Charset = Charset.forName("windows-31j")

fun doc(html: String, url: String) = parseFutaba(html.toByteArray(SJIS), url)

/** Source wired to canned Shift_JIS pages; [requests] records every URL it asked for. */
class FakeSite(private val pages: Map<String, String>, private val errorCode: Int = 404) {
    val requests = mutableListOf<String>()
    val source = TwochanSource().apply {
        onAttach(
            OkHttpClient.Builder().addInterceptor { chain ->
                val url = chain.request().url.toString()
                requests += url
                val page = pages[url]
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(if (page == null) errorCode else 200).message("fake")
                    .body((page ?: "").toByteArray(SJIS).toResponseBody()).build()
            }.build().asTestSourceRuntime(),
        )
    }
}
