package com.webby.sdk.android

import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import com.webby.sdk.WebbySessionResult
import com.webby.sdk.config.GadgetCorner

/**
 * Host-owned presentation seam used by the Android SDK.
 *
 * Webby may not resize or serialize an arbitrary host application. The host
 * supplies a root container and owns capture/restore of its compact state;
 * the SDK owns browser policy, session state, and the browser surface placed
 * inside this container.
 */
interface WebbyAndroidHost {
    /** Root container in the host's supported view hierarchy. */
    val root: ViewGroup

    /**
     * Host content hidden while the browser is expanded. When null, the SDK
     * uses [root] for snapshot capture and visibility coordination.
     */
    val hostContent: View? get() = null

    /** Captures the host's compact representation before Webby opens. */
    fun captureHostSnapshot(): HostSnapshotHandle?

    /** Restores the host state after Webby closes. */
    fun restoreHost(snapshot: HostSnapshotHandle?)

    /** Called when the SDK changes the compact gadget corner. */
    fun onGadgetPositionChanged(corner: GadgetCorner)

    /** Called after every committed session-state transition. */
    fun onStateChanged(snapshot: WebbyAndroidSessionSnapshot) = Unit

    /** Called when an in-app session begins. */
    fun onSessionStarted(sessionId: String, url: String) = Unit

    /** Called when an in-app session closes with its measured result. */
    fun onSessionClosed(result: WebbySessionResult) = Unit

    /**
     * Called when a URL must leave the embedded browser.
     *
     * The host owns the actual system launch and any authentication callback
     * validation. [isAuth] is true for mandatory provider authentication.
     * Returning normally does not imply that the handoff succeeded.
     */
    fun onExternalHandoff(url: String, isAuth: Boolean) = Unit

    /** Called when the user asks to share the current page URL. */
    fun onShareRequested(url: String) = Unit

    /** Called when the user asks to open the current page in another app. */
    fun onOpenExternallyRequested(url: String) = Unit
}

/**
 * Host-owned snapshot handle.
 *
 * The SDK takes ownership of [bitmap] and recycles it when the gadget is torn
 * down. [release] must therefore release only other host resources.
 */
fun interface HostSnapshotHandle {
    /** Host-rendered compact image; null falls back to the SDK's placeholder. */
    val bitmap: Bitmap? get() = null

    /** Releases resources owned by the host snapshot. */
    fun release()
}
