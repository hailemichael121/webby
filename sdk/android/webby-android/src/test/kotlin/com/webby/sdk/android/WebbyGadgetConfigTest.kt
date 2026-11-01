package com.webby.sdk.android

import com.webby.sdk.config.GadgetConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WebbyGadgetConfigTest {
    @Test
    fun configureAppliesVisiblePortionDragAndTilt() {
        val gadget = WebbyGadgetView(RuntimeEnvironment.getApplication())

        gadget.configure(
            GadgetConfig(
                visiblePortion = 0.25,
                draggable = false,
                tiltDegrees = 8.0,
            ),
        )

        assertEquals(
            "visiblePortion must control the parked visible fraction",
            0.25f,
            gadget.visibleFraction,
            0.001f,
        )
        assertFalse("draggable=false must disable gadget dragging", gadget.dragEnabled)
        assertEquals(
            "tiltDegrees must control the parked rotation",
            8f,
            gadget.tiltDegrees,
            0.001f,
        )
    }

    @Test
    fun configureClampsValuesToTheValidatedRange() {
        val gadget = WebbyGadgetView(RuntimeEnvironment.getApplication())

        gadget.configure(
            GadgetConfig(
                visiblePortion = 0.9,
                draggable = true,
                tiltDegrees = 40.0,
            ),
        )

        assertEquals(0.3f, gadget.visibleFraction, 0.001f)
        assertTrue(gadget.dragEnabled)
        assertEquals(12f, gadget.tiltDegrees, 0.001f)
    }
}
