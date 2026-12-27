package com.ruizlenato.karabau.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CreatedBookmarkIdTest {
    @Test
    fun readsIdFromTrpcResponse() {
        assertEquals("bookmark-123", createdBookmarkId("""{"result":{"data":{"json":{"id":"bookmark-123"}}}}"""))
    }

    @Test
    fun rejectsMissingEmptyAndMalformedResponses() {
        assertNull(createdBookmarkId(""))
        assertNull(createdBookmarkId("{}"))
        assertNull(createdBookmarkId("""{"result":{"data":{"json":{"id":""}}}}"""))
        assertNull(createdBookmarkId("""{"result":{"data":{"json":{"id":null}}}}"""))
    }

    @Test
    fun parsesTrpcErrorMessageFormats() {
        assertEquals(
            "User is not allowed to access resource",
            parseTrpcErrorMessage("""{"error":{"json":{"message":"User is not allowed to access resource"}}}""")
        )
        assertEquals(
            "Smart lists cannot be added to",
            parseTrpcErrorMessage("""{"error":{"message":"Smart lists cannot be added to"}}""")
        )
        assertEquals(
            "Plain error",
            parseTrpcErrorMessage("""{"message":"Plain error"}""")
        )
    }

    @Test
    fun rejectsMissingEmptyAndMalformedTrpcErrorMessages() {
        assertNull(parseTrpcErrorMessage(""))
        assertNull(parseTrpcErrorMessage("not json"))
        assertNull(parseTrpcErrorMessage("{}"))
        assertNull(parseTrpcErrorMessage("""{"error":{"json":{"message":null}}}"""))
        assertNull(parseTrpcErrorMessage("""{"error":{"json":{"message":"   "}}}"""))
    }
}
