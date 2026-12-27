package com.ruizlenato.karabau.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListModelsTest {
    private fun list(type: String, role: String) = SavedListItem(
        id = "list-1",
        name = "Reading",
        description = null,
        icon = "📚",
        parentId = null,
        type = type,
        query = null,
        isPublic = false,
        hasCollaborators = false,
        userRole = role
    )

    @Test
    fun displayNamesDistinguishParentsAndDuplicatePaths() {
        val parent = list("manual", "owner").copy(id = "parent", name = "Projects")
        val nested = parent.copy(id = "nested", name = "Reading", parentId = parent.id)
        val root = parent.copy(id = "root", name = "Reading")
        assertEquals("Projects / Reading", listDisplayName(nested, listOf(parent, nested, root)))
        val duplicate = root.copy(id = "other")
        assertEquals("Reading (root)", listDisplayName(root, listOf(root, duplicate)))
    }

    @Test
    fun onlyEditableManualListsAcceptBookmarks() {
        assertTrue(list("manual", "owner").canAcceptBookmarks())
        assertTrue(list("manual", "editor").canAcceptBookmarks())
        assertFalse(list("manual", "viewer").canAcceptBookmarks())
        assertFalse(list("manual", "unknown").canAcceptBookmarks())
        assertFalse(list("smart", "owner").canAcceptBookmarks())
        assertFalse(list("smart", "editor").canAcceptBookmarks())
    }
}
