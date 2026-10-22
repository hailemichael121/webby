import type { WebbyErrorCode, WebbyRouteAction } from "@webby/public-types";

/**
 * Stable policy reason codes emitted by the reference engine.
 *
 * Native implementations should preserve these categories even if their
 * human-readable diagnostics differ. A blocked decision always has
 * `normalizedUrl: null`.
 */
export type PolicyReason =
  | "invalid_url"
  | "cleartext_http"
  | "nonstandard_port"
  | "unsupported_scheme"
  | "special_scheme_handoff"
  | "mandatory_auth"
  | "blocklist"
  | "strict_allowlist"
  | "routing_rule"
  | "default_action";

/** Source of a matched policy rule. */
export type PolicyMatchKind =
  | "parse"
  | "mandatory_auth"
  | "blocklist"
  | "allowlist"
  | "routing"
  | "special_scheme"
  | "default";

/** Identifies the rule that produced a policy decision. */
export interface PolicyMatch {
  /** Stable rule identifier, unique within its policy source. */
  readonly id: string;
  /** Category that produced the match. */
  readonly kind: PolicyMatchKind;
}

/** One explicit host/path routing rule supplied by application configuration. */
export interface RoutingRule {
  /** Stable identifier used in decisions and diagnostics. */
  readonly id?: string;
  /** Exact host or explicit `*.subdomain` wildcard. */
  readonly host: string;
  /** Whether the bare host and all of its subdomains match. */
  readonly includeSubdomains?: boolean;
  /** Segment-aware path prefix beginning with `/`. */
  readonly pathPrefix?: string;
  /** Action applied when the rule matches. */
  readonly action: WebbyRouteAction;
}

/**
 * Application-configurable policy input.
 *
 * Mandatory authentication policy is intentionally absent: it lives in
 * `mandatory-auth.ts` and cannot be weakened by this object.
 */
export interface PolicyConfig {
  /** Action used when no more specific rule matches. Defaults to `block`. */
  readonly defaultAction?: WebbyRouteAction;
  /** When true, every HTTPS host must match the allowlist. */
  readonly strictAllowlist?: boolean;
  /** Exact hosts or explicit `*.subdomain` wildcards allowed in strict mode. */
  readonly allowlist?: readonly string[];
  /** Exact hosts or explicit `*.subdomain` wildcards blocked before allowlisting. */
  readonly blocklist?: readonly string[];
  /** Explicit host/path routing rules. */
  readonly routingRules?: readonly RoutingRule[];
}

/** Deterministic output of the URL policy pipeline. */
export interface PolicyDecision {
  /** Selected route action. */
  readonly action: WebbyRouteAction;
  /** Canonical URL for non-blocked actions, or null when blocked. */
  readonly normalizedUrl: string | null;
  /** Stable reason category for the decision. */
  readonly reason: PolicyReason;
  /** Matched rule, or the parse/default pseudo-rule. */
  readonly matchedRule: PolicyMatch | null;
  /** Stable error code for blocked decisions. */
  readonly errorCode?: WebbyErrorCode;
}

/** Normalized HTTPS target accepted by the WebView policy. */
export interface NormalizedHttpsUrl {
  /** Discriminator for an HTTPS URL. */
  readonly kind: "https";
  /** Canonical serialized URL with normalized host and no default port. */
  readonly url: string;
  /** Lowercase canonical host without a trailing dot. */
  readonly host: string;
  /** Encoded pathname used for policy matching. */
  readonly path: string;
}

/** Validated hostless special-scheme target for operating-system handoff. */
export interface NormalizedExternalUrl {
  /** Discriminator for a hostless external scheme. */
  readonly kind: "external";
  /** One of the approved external handoff schemes. */
  readonly scheme: "mailto" | "tel" | "sms";
  /** Canonical serialized handoff URL. */
  readonly url: string;
}

/** Result of parsing and normalizing a candidate URL. */
export type NormalizedUrl = NormalizedHttpsUrl | NormalizedExternalUrl;

/** Successful URL normalization. */
export interface NormalizeSuccess {
  /** Discriminator for a successful parse. */
  readonly ok: true;
  /** Normalized target details. */
  readonly value: NormalizedUrl;
}

/** Blocked URL normalization. */
export interface NormalizeFailure {
  /** Discriminator for a failed parse or mandatory rejection. */
  readonly ok: false;
  /** Stable error code for the rejection. */
  readonly errorCode: WebbyErrorCode;
  /** Stable policy reason for the rejection. */
  readonly reason: PolicyReason;
}

/** Result of parsing and normalizing a candidate URL. */
export type NormalizeResult = NormalizeSuccess | NormalizeFailure;

/** One evaluated URL in a redirect chain. */
export interface RedirectHop {
  /** URL exactly as supplied for this hop. */
  readonly url: string;
  /** Policy decision for this hop. */
  readonly decision: PolicyDecision;
}

/** Final result of evaluating a redirect chain. */
export interface RedirectChainResult {
  /** Original navigation URL. */
  readonly startUrl: string;
  /** Evaluated hops up to and including the first non-`in_app` decision. */
  readonly hops: readonly RedirectHop[];
  /** Decision for the final evaluated hop. */
  readonly finalDecision: PolicyDecision;
}
