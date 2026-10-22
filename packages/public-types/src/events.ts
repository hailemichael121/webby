import type { WebbyErrorCode } from "./errors.ts";
import type { WebbyResult } from "./result.ts";

/**
 * Payload emitted when a browser session successfully opens in Webby.
 */
export interface WebbyOpenedEvent {
  /** Session identifier shared by all events in this lifecycle. */
  readonly sessionId: string;
  /** Canonical URL initially loaded by the session. */
  readonly url: string;
  /** ISO-8601 timestamp recorded by the SDK. */
  readonly timestamp: string;
}

/**
 * Payload emitted for a main-frame or subframe navigation.
 */
export interface WebbyNavigatedEvent {
  /** Session identifier shared by all events in this lifecycle. */
  readonly sessionId: string;
  /** Canonical URL that navigation is moving to. */
  readonly url: string;
  /** True only for top-level main-frame navigation. */
  readonly isMainFrame: boolean;
  /** ISO-8601 timestamp recorded by the SDK. */
  readonly timestamp: string;
}

/**
 * Payload emitted when qualifying session time advances.
 */
export interface WebbyTickEvent {
  /** Session identifier shared by all events in this lifecycle. */
  readonly sessionId: string;
  /** Qualifying seconds accumulated so far. */
  readonly secondsSpent: number;
  /** Seconds required for completion at session start. */
  readonly secondsRequired: number;
  /** Whether the timer is currently paused by policy or lifecycle. */
  readonly paused: boolean;
  /** ISO-8601 timestamp recorded by the SDK. */
  readonly timestamp: string;
}

/**
 * Payload emitted when the configured timer requirement is reached.
 */
export interface WebbyCompletedEvent {
  /** Session identifier shared by all events in this lifecycle. */
  readonly sessionId: string;
  /** Result snapshot at the moment the timer requirement was reached. */
  readonly result: WebbyResult;
  /** ISO-8601 timestamp recorded by the SDK. */
  readonly timestamp: string;
}

/**
 * Payload emitted exactly once when a session closes.
 */
export interface WebbyClosedEvent {
  /** Session identifier shared by all events in this lifecycle. */
  readonly sessionId: string;
  /** Final deterministic result of the session. */
  readonly result: WebbyResult;
  /** ISO-8601 timestamp recorded by the SDK. */
  readonly timestamp: string;
}

/**
 * Payload emitted when policy refuses a main-frame or subframe navigation.
 */
export interface WebbyBlockedEvent {
  /** Session identifier shared by all events in this lifecycle. */
  readonly sessionId: string;
  /** Canonical URL that policy refused to load. */
  readonly url: string;
  /** True only when the blocked navigation was a main-frame request. */
  readonly isMainFrame: boolean;
  /** Stable policy reason code, for example `mandatory_auth` or `blocklist`. */
  readonly reason: string;
  /** Stable machine-readable error code associated with the block. */
  readonly errorCode: WebbyErrorCode;
  /** ISO-8601 timestamp recorded by the SDK. */
  readonly timestamp: string;
}

/**
 * Payload emitted for a navigation, configuration, or platform error.
 */
export interface WebbyErrorEvent {
  /** Session identifier, or null when initialization failed before a session. */
  readonly sessionId: string | null;
  /** Stable machine-readable error code. */
  readonly code: WebbyErrorCode;
  /** Safe user-facing message containing no secrets or page content. */
  readonly message: string;
  /** ISO-8601 timestamp recorded by the SDK. */
  readonly timestamp: string;
}

/**
 * Payload emitted when an official system authentication session returns.
 *
 * The callback URL is delivered to the host for validation and token
 * exchange. Webby never receives, stores, logs, or forwards tokens or
 * credentials.
 */
export interface WebbyAuthReturnEvent {
  /** Session identifier for the authentication handoff. */
  readonly sessionId: string;
  /** Callback URL returned by the official authentication session. */
  readonly callbackUrl: string;
  /** ISO-8601 timestamp recorded by the SDK. */
  readonly timestamp: string;
}

/**
 * Strongly typed mapping from public event name to payload.
 *
 * Adapters must use this map rather than untyped payloads.
 */
export interface WebbyEventMap {
  /** A browser session opened successfully. */
  readonly opened: WebbyOpenedEvent;
  /** Main-frame or subframe navigation started or completed. */
  readonly navigated: WebbyNavigatedEvent;
  /** Qualifying session time advanced. */
  readonly tick: WebbyTickEvent;
  /** The configured timer requirement was reached. */
  readonly completed: WebbyCompletedEvent;
  /** A browser session closed with a deterministic result. */
  readonly closed: WebbyClosedEvent;
  /** Policy refused a navigation. */
  readonly blocked: WebbyBlockedEvent;
  /** A safe, machine-readable error was raised. */
  readonly error: WebbyErrorEvent;
  /** An official authentication session returned a callback URL. */
  readonly auth_return: WebbyAuthReturnEvent;
}

/** All event names accepted by `Webby.on()`. */
export type WebbyEventName = keyof WebbyEventMap;

/** Callback invoked for a specific event with its exact payload type. */
export type WebbyEventListener<E extends WebbyEventName> = (
  payload: WebbyEventMap[E],
) => void;

/** Removes a previously registered listener when called. */
export type WebbyUnsubscribe = () => void;

/**
 * Runtime event-name table for adapters and diagnostics.
 *
 * Values are the canonical strings accepted by `Webby.on()`.
 */
export const WEBBY_EVENT_NAMES = Object.freeze({
  opened: "opened",
  navigated: "navigated",
  tick: "tick",
  completed: "completed",
  closed: "closed",
  blocked: "blocked",
  error: "error",
  auth_return: "auth_return",
} as const satisfies Record<WebbyEventName, WebbyEventName>);
