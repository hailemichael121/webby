package com.webby.sdk.android

import com.webby.sdk.config.GadgetCorner
import org.junit.Assert.assertEquals
import org.junit.Test

class WebbyAndroidSessionStateTest {
    @Test
    fun `idle snapshot has no URL and default corner`() {
        val snapshot = WebbyAndroidSessionSnapshot(WebbyAndroidSessionState.IDLE)

        assertEquals("idle state must not expose an active URL", null, snapshot.url)
        assertEquals(GadgetCorner.BOTTOM_RIGHT, snapshot.gadgetCorner)
    }

    @Test
    fun `compact snapshot preserves explicit corner`() {
        val snapshot = WebbyAndroidSessionSnapshot(
            state = WebbyAndroidSessionState.COMPACT,
            url = "https://example.com/",
            gadgetCorner = GadgetCorner.TOP_RIGHT,
        )

        assertEquals(WebbyAndroidSessionState.COMPACT, snapshot.state)
        assertEquals(GadgetCorner.TOP_RIGHT, snapshot.gadgetCorner)
    }
}
