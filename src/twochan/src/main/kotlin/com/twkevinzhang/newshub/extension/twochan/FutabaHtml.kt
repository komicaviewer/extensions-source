package com.twkevinzhang.newshub.extension.twochan

import java.nio.charset.Charset
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

private val FUTABA_CHARSET: Charset = Charset.forName("windows-31j")

internal val ALLOWED_HOSTS: Set<String> =
    listOf("cgi", "dat", "dec", "img", "jun", "may", "nov", "www", "zip")
        .mapTo(mutableSetOf()) { "$it.2chan.net" }

internal fun parseFutaba(bytes: ByteArray, url: String): Document =
    Jsoup.parse(String(bytes, FUTABA_CHARSET), url)
