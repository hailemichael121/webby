package com.webby.sdk.android

/** Insets supplied by the host for the SDK-owned browser surface. */
data class WebbyWindowInsets(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
    val imeBottom: Int = 0,
) {
    val obstructedBottom: Int
        get() = maxOf(bottom, imeBottom)
}
