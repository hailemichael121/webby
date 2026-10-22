package com.webby.sdk

enum class WebbyCloseReason(val wire: String) {
    COMPLETED("completed"),
    CLOSED_BY_USER("closed_by_user"),
    CLOSED_BY_APP("closed_by_app"),
    ERROR("error"),
    BLOCKED("blocked"),
    HANDED_OFF_EXTERNAL("handed_off_external"),
    HANDED_OFF_AUTH("handed_off_auth"),
    ;

    val isHandoff: Boolean
        get() = this == HANDED_OFF_EXTERNAL || this == HANDED_OFF_AUTH
}

/**
 * Deterministic session result.
 *
 * A client-side timer is a measurement result, never proof of attention.
 * Results never contain page content, credentials, cookies, or form data.
 */
data class WebbySessionResult(
    val sessionId: String,
    val url: String,
    val secondsSpent: Int,
    val secondsRequired: Int,
    val completed: Boolean,
    val leftEarly: Boolean,
    val reason: WebbyCloseReason,
) {
    init {
        require(secondsSpent >= 0) { "secondsSpent must be non-negative" }
        require(secondsRequired >= 0) { "secondsRequired must be non-negative" }
        require(!reason.isHandoff || (secondsSpent == 0 && secondsRequired == 0 && !completed)) {
            "handoff results cannot carry time or completion"
        }
    }

    companion object {
        fun closed(
            sessionId: String,
            url: String,
            timer: SessionTimerSnapshot,
            reason: WebbyCloseReason,
        ): WebbySessionResult {
            require(!reason.isHandoff) { "use handoff() for external or auth handoffs" }
            return WebbySessionResult(
                sessionId = sessionId,
                url = url,
                secondsSpent = timer.secondsSpent,
                secondsRequired = timer.secondsRequired,
                completed = timer.completed,
                leftEarly = reason == WebbyCloseReason.CLOSED_BY_USER && !timer.completed,
                reason = reason,
            )
        }

        fun handoff(
            sessionId: String,
            url: String,
            reason: WebbyCloseReason,
        ): WebbySessionResult {
            require(reason.isHandoff) { "handoff reason must describe an external or auth handoff" }
            return WebbySessionResult(
                sessionId = sessionId,
                url = url,
                secondsSpent = 0,
                secondsRequired = 0,
                completed = false,
                leftEarly = false,
                reason = reason,
            )
        }
    }
}
