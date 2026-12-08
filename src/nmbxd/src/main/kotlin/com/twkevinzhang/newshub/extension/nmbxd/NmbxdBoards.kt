package com.twkevinzhang.newshub.extension.nmbxd

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import com.twkevinzhang.extension_api.model.Board
import com.twkevinzhang.extension_api.model.BoardCategory

internal sealed interface NmbBoardRef {
    data class Forum(val fid: Int) : NmbBoardRef
    data class Timeline(val id: Int) : NmbBoardRef
}

internal data class NmbCatalogEntry(val categoryId: String, val board: Board)

internal object NmbxdBoards {
    const val TIMELINE_CATEGORY_ID = "timeline"
    private const val TIMELINE_CATEGORY_NAME = "时间线"
    private const val TIMELINE_PLACEHOLDER_FID = -1

    /** Level 3 forums are staff-only; even a signed-in reader cannot open them. */
    private const val MAX_READABLE_PERMISSION_LEVEL = 2
    private const val MAX_DESCRIPTION_LENGTH = 200

    fun categories(groups: List<NmbForumGroup>): List<BoardCategory> =
        listOf(BoardCategory(TIMELINE_CATEGORY_ID, TIMELINE_CATEGORY_NAME)) +
            groups.map { BoardCategory(groupCategoryId(it.id), it.name) }

    fun catalog(sourceId: String, groups: List<NmbForumGroup>, timelines: List<NmbTimeline>): List<NmbCatalogEntry> {
        val timelineEntries = timelines.map { timeline ->
            NmbCatalogEntry(
                TIMELINE_CATEGORY_ID,
                Board(
                    sourceId = sourceId,
                    url = NmbxdUrls.timelineWebUrl(timeline.id),
                    name = NmbxdContentParser.plainText(timeline.displayName) ?: timeline.name,
                    description = NmbxdContentParser.plainText(timeline.notice),
                ),
            )
        }
        val forumEntries = groups.flatMap { group ->
            group.forums
                .filter { it.id != TIMELINE_PLACEHOLDER_FID && it.permissionLevel <= MAX_READABLE_PERMISSION_LEVEL }
                .map { forum ->
                    NmbCatalogEntry(
                        groupCategoryId(group.id),
                        Board(
                            sourceId = sourceId,
                            url = NmbxdUrls.forumWebUrl(forum.id),
                            name = NmbxdContentParser.plainText(forum.showName) ?: forum.name,
                            description = NmbxdContentParser.plainText(forum.msg)?.take(MAX_DESCRIPTION_LENGTH),
                        ),
                    )
                }
        }
        return timelineEntries + forumEntries
    }

    fun parseBoardUrl(url: String): NmbBoardRef? {
        val parsed = url.toHttpUrlOrNull() ?: return null
        if (parsed.host != NmbxdUrls.BASE.host) return null
        val segments = parsed.pathSegments
        if (segments.size != 4 || segments[0] != "Forum" || segments[2] != "id") return null
        val id = segments[3].toIntOrNull() ?: return null
        return when (segments[1]) {
            "showf" -> NmbBoardRef.Forum(id)
            "timeline" -> NmbBoardRef.Timeline(id)
            else -> null
        }
    }

    private fun groupCategoryId(groupId: String) = "group:$groupId"
}
