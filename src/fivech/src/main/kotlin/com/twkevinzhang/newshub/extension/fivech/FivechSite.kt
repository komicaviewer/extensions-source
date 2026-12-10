package com.twkevinzhang.newshub.extension.fivech

import java.nio.charset.Charset

internal val FIVECH_CHARSET: Charset = Charset.forName("windows-31j")

/** The signed network policy takes exact hosts only, so a board on a new server needs a release. */
internal val ALLOWED_HOSTS: Set<String> =
    listOf(
        "ace", "agree", "asahi", "eagle", "egg", "fate", "greta", "hayabusa9", "headline", "kes", "kizuna", "krsw",
        "lavender", "mao", "medaka", "menu", "mevius", "mi", "nhk2", "nova", "pug", "rio2016", "sora", "tanuki",
    ).mapTo(mutableSetOf()) { "$it.5ch.io" } + setOf("mercury.bbspink.com", "phoebe.bbspink.com")

/** 5ch moved from .net to .io; saved subscriptions and in-post links may still carry the old one. */
internal fun currentDomain(url: String): String = url.replace(".5ch.net/", ".5ch.io/")
