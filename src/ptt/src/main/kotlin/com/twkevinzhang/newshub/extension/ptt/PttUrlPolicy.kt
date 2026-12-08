package com.twkevinzhang.newshub.extension.ptt

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Keeps network requests limited to PTT while allowing safe media links in article content. */
internal object PttUrlPolicy {
    private const val HOST = "www.ptt.cc"
    private const val IMGUR_IMAGE_HOST = "i.imgur.com"
    private const val IMGUR_PAGE_HOST = "imgur.com"

    /**
     * Image hosts PTT articles commonly embed. They must match the resource hosts in
     * source-host-contracts.json; the Host serves resources only over HTTPS and without redirects.
     */
    private val IMAGE_HOSTS = setOf(
        IMGUR_IMAGE_HOST, "i.mopix.cc", "i.meee.com.tw", "i.urusai.cc", "l.urusai.cc", "i.verb.tw",
        "pbs.twimg.com", "imgpoi.com", "iili.io", "i.ibb.co", "i.postimg.cc", "files.catbox.moe",
        "images.plurk.com", "duk.tw",
    )
    private val IMGUR_DIRECT_IMAGE = Regex("[A-Za-z0-9]+\\.(?:jpe?g|png|gif|webp)", RegexOption.IGNORE_CASE)
    private val BOARD_NAME = Regex("[A-Za-z0-9_-]{1,64}")

    fun isBoardName(value: String): Boolean = BOARD_NAME.matches(value)

    fun popularBoardsUrl(): String = "https://$HOST/bbs/index.html"

    fun boardUrl(boardName: String): String {
        require(isBoardName(boardName)) { "Invalid PTT board name: $boardName" }
        return "https://$HOST/bbs/$boardName/index.html"
    }

    fun boardNameFromUrl(url: String): String? = trustedPttUrl(url)?.pathSegments
        ?.let { segments ->
            if (
                segments.size == 3 && segments[0] == "bbs" && isBoardName(segments[1]) &&
                BOARD_INDEX.matches(segments[2])
            ) segments[1] else null
        }

    fun articleUrl(url: String): String? {
        val parsed = trustedPttUrl(url) ?: return null
        val segments = parsed.pathSegments
        return parsed.toString().takeIf {
            segments.size == 3 && segments[0] == "bbs" && isBoardName(segments[1]) &&
                ARTICLE_FILE.matches(segments[2])
        }
    }

    fun resolveArticle(baseUrl: String, href: String): String? =
        trustedPttUrl(baseUrl)?.resolve(href)?.toString()?.let(::articleUrl)

    fun safeExternalUrl(value: String): String? {
        val url = value.toHttpUrlOrNull()
            ?.takeIf { it.scheme == "https" || it.scheme == "http" }
            ?: return null
        val segments = url.pathSegments
        // imgur.com/<id>.<ext> only redirects to i.imgur.com, which the Host does not follow.
        if (url.host == IMGUR_PAGE_HOST && segments.size == 1 && IMGUR_DIRECT_IMAGE.matches(segments[0])) {
            return url.newBuilder().scheme("https").host(IMGUR_IMAGE_HOST).build().toString()
        }
        return if (url.host in IMAGE_HOSTS && url.scheme == "http") {
            url.newBuilder().scheme("https").build().toString()
        } else {
            url.toString()
        }
    }

    fun trustedPttUrl(value: String): HttpUrl? = value.toHttpUrlOrNull()?.takeIf {
        it.scheme == "https" && it.host == HOST && it.port == 443
    }

    private val ARTICLE_FILE = Regex("M\\.[A-Za-z0-9]+\\.[A-Za-z0-9]+\\.[A-Za-z0-9]+\\.html")
    private val BOARD_INDEX = Regex("index(?:\\d+)?\\.html")
}
