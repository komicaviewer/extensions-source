package com.twkevinzhang.newshub.extension.nmbxd

import com.google.gson.annotations.SerializedName

internal data class NmbForumGroup(
    val id: String,
    val name: String,
    val forums: List<NmbForum>,
)

internal data class NmbForum(
    val id: Int,
    val name: String,
    val showName: String?,
    val msg: String?,
    @SerializedName("permission_level") val permissionLevel: Int,
)

internal data class NmbTimeline(
    val id: Int,
    val name: String,
    @SerializedName("display_name") val displayName: String?,
    val notice: String?,
    @SerializedName("max_page") val maxPage: Int,
)

/** A thread or reply. [replies] is present on thread-level objects only. */
internal data class NmbPost(
    val id: Long,
    val fid: Int?,
    @SerializedName("ReplyCount") val replyCount: Int?,
    val img: String?,
    val ext: String?,
    val now: String?,
    @SerializedName("user_hash") val userHash: String?,
    val name: String?,
    val title: String?,
    val content: String?,
    val admin: Int?,
    @SerializedName("Replies") val replies: List<NmbPost>?,
    @SerializedName("RemainReplies") val remainReplies: Int?,
)

internal data class NmbError(val success: Boolean?, val error: String?)
