/**
 * Stable reason attached to every completed `Webby.open()` call.
 *
 * `handed_off_external` and `handed_off_auth` describe routing decisions, not
 * viewing sessions. They never imply that content was displayed or measured.
 */
export type WebbyCloseReason =
  | "completed"
  | "closed_by_user"
  | "closed_by_app"
  | "error"
  | "blocked"
  | "handed_off_external"
  | "handed_off_auth";

/** The subset of reasons that describe an external or authentication handoff. */
export type WebbyHandoffReason = Extract<
  WebbyCloseReason,
  "handed_off_external" | "handed_off_auth"
>;

/**
 * Deterministic result of a Webby session.
 *
 * A client-side timer is a measurement result, never proof of attention or
 * content consumption. Results never contain page content, credentials,
 * cookies, or form data.
 */
export interface WebbyResult {
  /** Identifier correlating lifecycle events for this session. */
  readonly sessionId: string;
  /** Final normalized URL, or the handoff target when no page was opened. */
  readonly url: string;
  /** Qualifying seconds measured for this session. */
  readonly secondsSpent: number;
  /** Seconds that were required for completion at session start. */
  readonly secondsRequired: number;
  /** Whether the configured timer requirement was satisfied. */
  readonly completed: boolean;
  /** Whether the user closed the session before the timer requirement. */
  readonly leftEarly: boolean;
  /** Stable reason describing how the session ended. */
  readonly reason: WebbyCloseReason;
}

/**
 * A handoff result with literal zero timing values.
 *
 * The narrowed literal fields make it impossible to accidentally feed a
 * handoff result into reward or viewing logic that expects real timing.
 */
export interface WebbyHandoffResult extends WebbyResult {
  readonly secondsSpent: 0;
  readonly secondsRequired: 0;
  readonly completed: false;
  readonly leftEarly: false;
  readonly reason: WebbyHandoffReason;
}

/** Input used to build an external or authentication handoff result. */
export interface WebbyHandoffResultInput {
  /** Identifier generated for the attempted open call. */
  readonly sessionId: string;
  /** Canonical URL that was handed to the operating system. */
  readonly url: string;
  /** Handoff reason matching the policy decision. */
  readonly reason: WebbyHandoffReason;
}

/**
 * Builds the only valid zero-timing result for an external or auth handoff.
 *
 * Use this helper instead of constructing timing fields manually. Handoffs
 * start no timer, never mark content as viewed, and are never "left early"
 * because no browsing session existed.
 */
export function createHandoffResult(
  input: WebbyHandoffResultInput,
): WebbyHandoffResult {
  return {
    sessionId: input.sessionId,
    url: input.url,
    secondsSpent: 0,
    secondsRequired: 0,
    completed: false,
    leftEarly: false,
    reason: input.reason,
  };
}
