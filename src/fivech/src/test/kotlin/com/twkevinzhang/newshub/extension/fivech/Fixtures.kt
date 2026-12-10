package com.twkevinzhang.newshub.extension.fivech

import com.twkevinzhang.newshub.extension.runtime.asTestSourceRuntime
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

const val MENU_JSON = """{"menu_list":[
 {"category_name":"PC等","category_content":[
   {"url":"https://egg.5ch.io/software/","board_name":"ソフトウェア"},
   {"url":"https://mevius.5ch.io/linux/","board_name":"Linux"},
   {"url":"https://twitter.com/5ch_io","board_name":"twitter"},
   {"url":"https://new.5ch.io/future/","board_name":"未登録ホスト"}]},
 {"category_name":"BBSPINK","category_content":[
   {"url":"https://mercury.bbspink.com/avplus/","board_name":"AV+"}]}]}"""

/** Source wired to canned pages; [requests] records every URL it asked for. */
class FakeSite(private val pages: Map<String, String>, private val errorCode: Int = 404) {
    val requests = mutableListOf<String>()
    val source = FivechSource().apply {
        onAttach(
            OkHttpClient.Builder().addInterceptor { chain ->
                val url = chain.request().url.toString()
                requests += url
                val page = pages[url]
                val bytes = page.orEmpty().toByteArray(if (url.endsWith(".json")) Charsets.UTF_8 else FIVECH_CHARSET)
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(if (page == null) errorCode else 200).message("fake")
                    .body(bytes.toResponseBody()).build()
            }.build().asTestSourceRuntime(),
        )
    }
}
