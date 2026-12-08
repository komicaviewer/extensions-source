package com.twkevinzhang.gamer_api.model

/** One moreCommend.php response: comments newest first, and the cursor for older ones (0 = none). */
data class GCommentPage(
    val comments: List<GComment>,
    val nextSnC: Long,
)
