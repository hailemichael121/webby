package com.webby.sdk.android

import android.view.ViewGroup
import com.webby.sdk.config.GadgetCorner

/**
 * Host-owned presentation seam used by the Android SDK.
 *
 * Webby may not resize or serialize an arbitrary host application. The host
 * supplies a root container and owns capture/restore of its compact state;
 * the SDK owns browser policy, session state, and the WebView surface placed
 * inside this container.
 */
interface WebbyAndroidHost {
    /** Root container in the host's supported view hierarchy. */
    val root: ViewGroup

    /** Captures the host's compact representation before Webby opens. */
    fun captureHostSnapshot(): HostSnapshotHandle?

    /** Restores the host state after Webby closes. */
    fun restoreHost(snapshot: HostSnapshotHandle?)

    /** Called when the SDK changes the compact gadget corner. */
    fun onGadgetPositionChanged(corner: GadgetCorner)
}

/** Opaque host-owned snapshot handle; Webby never inspects host state. */
fun interface HostSnapshotHandle {
    /** Releases resources owned by the host snapshot. */
    fun release()
}
