package com.ruizlenato.karabau.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookmarkTitleTest {
    @Test
    fun `prefers a nonblank bookmark title`() {
        assertEquals("Custom title", bookmarkTitle("Custom title", "Page title"))
    }

    @Test
    fun `uses the page title when the bookmark title is missing or blank`() {
        assertEquals("Page title", bookmarkTitle(null, "Page title"))
        assertEquals("Page title", bookmarkTitle("  ", "Page title"))
    }

    @Test
    fun `returns null when neither title is usable`() {
        assertNull(bookmarkTitle(null, null))
        assertNull(bookmarkTitle(" ", "\t"))
    }
}
