import type {
  WebbyEnvironment,
  WebbyGadgetCorner,
  WebbyRouteAction,
} from "@webby/public-types";

/** Theme appearance mode selected by configuration. */
export type WebbyThemeMode = "light" | "dark" | "auto";

/** Approved built-in theme preset identifiers. */
export type WebbyThemePreset =
  | "webby"
  | "clear"
  | "midnight"
  | "ember"
  | "mono"
  | "contrast";

/** Timing modes supported by the session timer. */
export type WebbyTimerMode = "visible_time" | "active_visible";

/** Browser storage modes declared by configuration. */
export type WebbySessionMode = "isolated" | "persistent" | "per_domain";

/** Local error page behavior. */
export type WebbyErrorDisplayMode = "inline" | "system";

/** Approved analytics event names from the product event catalog. */
export type WebbyAnalyticsEvent =
  | "link_opened"
  | "link_blocked"
  | "link_sent_external"
  | "page_loaded"
  | "time_on_link"
  | "bounce"
  | "timer_completed"
  | "timer_abandoned"
  | "browser_minimized"
  | "browser_expanded"
  | "browser_closed"
  | "error_shown";

/** One explicit URL routing rule in application configuration. */
export interface WebbyConfigRoutingRule {
  /** Optional stable identifier used by policy decisions. */
  readonly id?: string;
  /** Exact host or explicit `*.subdomain` wildcard. */
  readonly host: string;
  /** Whether the bare host and its subdomains both match. */
  readonly includeSubdomains?: boolean;
  /** Segment-aware path prefix beginning with `/`. */
  readonly pathPrefix?: string;
  /** Action applied when this rule matches. */
  readonly action: WebbyRouteAction;
}

/** URL policy fields controlled by local or eligible remote configuration. */
export interface WebbyRulesConfig {
  /** Action used when no more specific rule matches. */
  readonly defaultAction: WebbyRouteAction;
  /** Require every HTTPS host to match the allowlist. */
  readonly strictAllowlist: boolean;
  /** Exact hosts or explicit `*.subdomain` wildcard patterns. */
  readonly allowlist: readonly string[];
  /** Blocked exact hosts or explicit `*.subdomain` wildcard patterns. */
  readonly blocklist: readonly string[];
  /** Explicit host/path routing rules. */
  readonly routingRules: readonly WebbyConfigRoutingRule[];
}

/** Appearance fields for the browser chrome. */
export interface WebbyThemeConfig {
  /** Requested light, dark, or automatic appearance. */
  readonly mode: WebbyThemeMode;
  /** Built-in starting token preset. */
  readonly preset: WebbyThemePreset;
  /** Six-digit hexadecimal accent color. */
  readonly accent: string;
  /** Corner radius in logical units. */
  readonly cornerRadius: number;
  /** Glass translucency strength from 0 to 1. */
  readonly glassIntensity: number;
}

/** Toolbar control visibility flags. */
export interface WebbyToolbarConfig {
  /** Show the back control. */
  readonly back: boolean;
  /** Show the forward control. */
  readonly forward: boolean;
  /** Show the reload control. */
  readonly reload: boolean;
  /** Show the share control. */
  readonly share: boolean;
  /** Show the open-externally control. */
  readonly openExternally: boolean;
  /** Show the close control. */
  readonly close: boolean;
}

/** Compact gadget appearance and interaction defaults. */
export interface WebbyGadgetConfig {
  /** Preferred resting corner. */
  readonly preferredCorner: WebbyGadgetCorner;
  /** Fraction of the gadget that remains visible from 0.05 to 0.3. */
  readonly visiblePortion: number;
  /** Whether the gadget can be dragged. */
  readonly draggable: boolean;
  /** Resting tilt in degrees from 0 to 12. */
  readonly tiltDegrees: number;
}

/** Timer policy defaults. */
export interface WebbyTimerConfig {
  /** Timing mode used for qualifying time. */
  readonly mode: WebbyTimerMode;
  /** Qualifying seconds required for completion. */
  readonly requiredSeconds: number;
  /** Pause qualifying time while minimized. */
  readonly pauseWhenMinimized: boolean;
  /** Pause qualifying time while the page is loading. */
  readonly pauseWhenLoading: boolean;
}

/** Session storage policy defaults. */
export interface WebbySessionConfig {
  /** Browser storage mode. */
  readonly mode: WebbySessionMode;
  /** Clear Webby-owned data when the session closes. */
  readonly clearOnClose: boolean;
  /** Retention period in days for persistent Webby-owned data. */
  readonly retentionDays: number;
}

/** Consent-aware analytics defaults. */
export interface WebbyAnalyticsConfig {
  /** Whether approved analytics events may be collected. */
  readonly enabled: boolean;
  /** Event names eligible for collection when enabled. */
  readonly events: readonly WebbyAnalyticsEvent[];
}

/** Local error-page behavior and approved safe copy. */
export interface WebbyErrorsConfig {
  /** Render Webby's local page or defer to the platform. */
  readonly mode: WebbyErrorDisplayMode;
  /** Whether to show the stable machine-readable error code. */
  readonly showErrorCode: boolean;
  /** Short heading for a blocked navigation. */
  readonly blockedTitle: string;
  /** Safe body copy for a blocked navigation. */
  readonly blockedMessage: string;
  /** Safe copy when the device is offline. */
  readonly offlineMessage: string;
  /** Safe copy for generic navigation failures. */
  readonly genericMessage: string;
}

/**
 * Fully materialized schemaVersion 1 configuration.
 *
 * Validation fills safe defaults, so every field is present on this type.
 * `schemaVersion` is the literal 1 to prevent cross-version mixing.
 */
export interface WebbyConfig {
  /** Configuration schema version. */
  readonly schemaVersion: 1;
  /** Runtime environment this configuration belongs to. */
  readonly environment: WebbyEnvironment;
  /** URL policy configuration. */
  readonly rules: WebbyRulesConfig;
  /** Theme configuration. */
  readonly theme: WebbyThemeConfig;
  /** Toolbar configuration. */
  readonly toolbar: WebbyToolbarConfig;
  /** Gadget configuration. */
  readonly gadget: WebbyGadgetConfig;
  /** Timer configuration. */
  readonly timer: WebbyTimerConfig;
  /** Session configuration. */
  readonly session: WebbySessionConfig;
  /** Analytics configuration. */
  readonly analytics: WebbyAnalyticsConfig;
  /** Error-page configuration. */
  readonly errors: WebbyErrorsConfig;
}
