package com.twkevinzhang.gamer_api.model

data class GThreadSummary(
    val title: String,
    val url: String,
    val preview: String,
    val gp: Int,
    val thumb: String?,

    /**
     * 列表頁的「互動」數，即回應數（不含 GP）
     */
    val interactions: Int,

    val popularity: Int,
    val posterName: String,
    val createdAt: String
)
