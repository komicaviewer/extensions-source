package com.twkevinzhang.newshub.extension.nmbxd

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/** X岛 changes domains from time to time; every site address lives here. */
internal object NmbxdUrls {
    val BASE: HttpUrl = "https://www.nmbxd1.com/".toHttpUrl()
    private const val IMAGE_BASE = "https://image.nmb.best"

    fun imageUrl(img: String, ext: String): String = "$IMAGE_BASE/image/$img$ext"
    fun thumbUrl(img: String, ext: String): String = "$IMAGE_BASE/thumb/$img$ext"

    fun forumWebUrl(fid: Int): String = BASE.resolve("Forum/showf/id/$fid").toString()
    fun timelineWebUrl(id: Int): String = BASE.resolve("Forum/timeline/id/$id").toString()
    fun threadWebUrl(tid: Long): String = BASE.resolve("t/$tid").toString()
}
