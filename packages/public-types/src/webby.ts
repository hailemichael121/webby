import type { WebbyEnvironment, WebbyGadgetCorner } from "./actions.ts";
import type {
  WebbyAuthReturnEvent,
  WebbyEventListener,
  WebbyEventName,
  WebbyUnsubscribe,
} from "./events.ts";
import type { WebbyResult } from "./result.ts";

/** Timer overrides available for a single `open()` call. */
export interface WebbyTimerOptions {
  /** Qualifying seconds required for completion. */
  readonly requiredSeconds?: number;
  /** Whether minimizing pauses qualifying time. */
  readonly pauseWhenMinimized?: boolean;
}

/** Theme overrides available for a single `open()` call. */
export interface WebbyThemeOptions {
  /** Requested appearance mode. */
  readonly mode?: "light" | "dark" | "auto";
  /** Six-digit hexadecimal accent color, for example `#8B84FF`. */
  readonly accent?: string;
}

/** Per-session options passed to `Webby.open()`. */
export interface WebbyOpenOptions {
  /** Timer overrides for this session only. */
  readonly timer?: WebbyTimerOptions;
  /** Theme overrides for this session only. */
  readonly theme?: WebbyThemeOptions;
  /** Host-defined attribution label that is never used as a security input. */
  readonly source?: string;
}

/** Options passed to `Webby.init()`. */
export interface WebbyInitOptions {
  /** Public application key. It carries no privileged authority. */
  readonly appKey: string;
  /** Runtime environment; defaults to production when omitted. */
  readonly environment?: WebbyEnvironment;
  /** Optional cached local schemaVersion 1 JSON; invalid input fails closed. */
  readonly configJson?: string;
}

/** Callback invoked when an official authentication session returns. */
export type WebbyAuthReturnListener = (payload: WebbyAuthReturnEvent) => void;

/**
 * Public Webby SDK surface implemented by every platform adapter.
 *
 * Async operations return promises. Close is idempotent. Events carry session
 * identifiers, and main-frame versus subframe navigation is explicit.
 */
export interface Webby {
  /** Initializes the SDK from cached local configuration without blocking on a network request. */
  init(options: WebbyInitOptions): Promise<void>;

  /** Opens a URL and resolves with a deterministic session or handoff result. */
  open(url: string, options?: WebbyOpenOptions): Promise<WebbyResult>;

  /** Closes the current session idempotently. */
  close(): Promise<void>;

  /** Minimizes the browser into the compact gadget when a session is active. */
  minimize(): Promise<void>;

  /** Expands the browser from the compact gadget when a session is active. */
  expand(): Promise<void>;

  /** Moves the compact gadget to a supported resting corner. */
  setGadgetPosition(corner: WebbyGadgetCorner): Promise<void>;

  /** Resolves true while a browser session is open or transitioning open. */
  isOpen(): Promise<boolean>;

  /**
   * Subscribes to a typed lifecycle event.
   *
   * The listener receives exactly the payload declared in `WebbyEventMap` for
   * the requested event name. The returned function unsubscribes.
   */
  on<E extends WebbyEventName>(
    event: E,
    listener: WebbyEventListener<E>,
  ): WebbyUnsubscribe;

  /**
   * Subscribes specifically to official authentication callback returns.
   *
   * The host validates the callback state and performs the token exchange.
   * Webby never handles tokens or credentials.
   */
  onAuthReturn(listener: WebbyAuthReturnListener): WebbyUnsubscribe;
}
