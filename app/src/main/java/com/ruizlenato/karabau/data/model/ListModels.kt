package com.ruizlenato.karabau.data.model

data class CreateListRequest(
    val name: String,
    val icon: String,
    val description: String? = null,
    val parentId: String? = null,
    val type: String = "manual"
)

data class SavedListItem(
    val id: String,
    val name: String,
    val description: String?,
    val icon: String,
    val parentId: String?,
    val type: String,
    val query: String?,
    val isPublic: Boolean,
    val hasCollaborators: Boolean,
    val userRole: String
)

fun listDisplayName(list: SavedListItem, lists: List<SavedListItem>): String {
    fun path(item: SavedListItem): String {
        val parts = mutableListOf(item.name)
        val visited = mutableSetOf(item.id)
        var parentId = item.parentId
        while (parentId != null && visited.add(parentId)) {
            val parent = lists.firstOrNull { it.id == parentId } ?: break
            parts.add(parent.name)
            parentId = parent.parentId
        }
        return parts.asReversed().joinToString(" / ")
    }
    val name = path(list)
    return if (lists.count { path(it) == name } > 1) "$name (${list.id})" else name
}

fun SavedListItem.canAcceptBookmarks(): Boolean =
    type == "manual" && (userRole == "owner" || userRole == "editor")
