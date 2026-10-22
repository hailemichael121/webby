import { readFileSync } from "node:fs";

import type { WebbyErrorCode, WebbyRouteAction } from "@webby/public-types";

/** Stable policy reason categories asserted by fixtures. */
export type FixtureReason =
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

/** One routing rule in a fixture configuration override. */
export interface FixtureRoutingRule {
  /** Optional stable rule identifier. */
  readonly id?: string;
  /** Exact host or `*.subdomain` wildcard. */
  readonly host: string;
  /** Whether the bare host and its subdomains both match. */
  readonly includeSubdomains?: boolean;
  /** Segment-aware path prefix. */
  readonly pathPrefix?: string;
  /** Action applied when the rule matches. */
  readonly action: WebbyRouteAction;
}

/** Partial policy configuration used by one fixture. */
export interface FixtureConfig {
  /** Action applied when no other rule matches. */
  readonly defaultAction?: WebbyRouteAction;
  /** Whether strict allowlisting is enabled. */
  readonly strictAllowlist?: boolean;
  /** Exact or wildcard allowlist patterns. */
  readonly allowlist?: readonly string[];
  /** Exact or wildcard blocklist patterns. */
  readonly blocklist?: readonly string[];
  /** Explicit routing rules. */
  readonly routingRules?: readonly FixtureRoutingRule[];
}

/** One cross-platform URL decision fixture. */
export interface WebbyUrlFixture {
  /** Stable fixture identifier referenced in test failures. */
  readonly id: string;
  /** Initial URL to evaluate. */
  readonly url: string;
  /** Optional policy override merged over the table default. */
  readonly config?: FixtureConfig;
  /** Optional redirect targets evaluated in order. */
  readonly redirectTargets?: readonly string[];
  /** Required expected route action. */
  readonly expectedAction: WebbyRouteAction;
  /** Expected stable reason category. */
  readonly expectedReason?: FixtureReason;
  /** Expected stable error code when the decision is blocked. */
  readonly expectedErrorCode?: WebbyErrorCode;
  /** Expected canonical URL when relevant. */
  readonly expectedNormalizedUrl?: string;
  /** Coverage tags such as `userinfo` or `redirect-chain`. */
  readonly tags: readonly string[];
}

/** Complete fixture table, which is also consumed by native engines. */
export interface FixtureTable {
  /** Fixture table schema version. */
  readonly schemaVersion: 1;
  /** Baseline policy merged with each fixture override. */
  readonly defaultConfig: FixtureConfig;
  /** Ordered fixture entries. */
  readonly fixtures: readonly WebbyUrlFixture[];
}

const fixtureFile = new URL("../fixtures.json", import.meta.url);
const parsed: unknown = JSON.parse(readFileSync(fixtureFile, "utf8"));

if (!isFixtureTable(parsed)) {
  throw new Error("fixtures.json does not match the expected fixture table shape");
}

/**
 * Complete fixture table loaded from the cross-platform JSON source of truth.
 *
 * Native engines read `fixtures.json` directly; TypeScript consumers can use
 * this object and its typed entries.
 */
export const fixtureTable: FixtureTable = parsed;

/** Ordered fixture entries from the shared JSON table. */
export const fixtures: readonly WebbyUrlFixture[] = fixtureTable.fixtures;

/** Baseline policy applied before each fixture's optional override. */
export const defaultFixtureConfig: FixtureConfig = fixtureTable.defaultConfig;

function isFixtureTable(value: unknown): value is FixtureTable {
  if (!isRecord(value)) {
    return false;
  }
  if (value.schemaVersion !== 1 || !isFixtureConfig(value.defaultConfig)) {
    return false;
  }
  if (!Array.isArray(value.fixtures)) {
    return false;
  }
  const ids = new Set<string>();
  return value.fixtures.every((entry) => {
    if (!isFixtureEntry(entry)) {
      return false;
    }
    if (ids.has(entry.id)) {
      return false;
    }
    ids.add(entry.id);
    return true;
  });
}

function isFixtureEntry(value: unknown): value is WebbyUrlFixture {
  if (!isRecord(value)) {
    return false;
  }
  if (typeof value.id !== "string" || value.id.length === 0) {
    return false;
  }
  if (typeof value.url !== "string" || value.url.length === 0) {
    return false;
  }
  if (!isAction(value.expectedAction)) {
    return false;
  }
  if (!Array.isArray(value.tags) || value.tags.length === 0) {
    return false;
  }
  if (!value.tags.every((tag) => typeof tag === "string" && tag.length > 0)) {
    return false;
  }
  if (value.config !== undefined && !isFixtureConfig(value.config)) {
    return false;
  }
  if (
    value.redirectTargets !== undefined &&
    (!Array.isArray(value.redirectTargets) ||
      !value.redirectTargets.every((target) => typeof target === "string"))
  ) {
    return false;
  }
  if (value.expectedReason !== undefined && typeof value.expectedReason !== "string") {
    return false;
  }
  if (
    value.expectedErrorCode !== undefined &&
    typeof value.expectedErrorCode !== "string"
  ) {
    return false;
  }
  return (
    value.expectedNormalizedUrl === undefined ||
    typeof value.expectedNormalizedUrl === "string"
  );
}

function isFixtureConfig(value: unknown): value is FixtureConfig {
  if (!isRecord(value)) {
    return false;
  }
  if (value.defaultAction !== undefined && !isAction(value.defaultAction)) {
    return false;
  }
  if (
    value.strictAllowlist !== undefined &&
    typeof value.strictAllowlist !== "boolean"
  ) {
    return false;
  }
  for (const key of ["allowlist", "blocklist"] as const) {
    const entries = value[key];
    if (
      entries !== undefined &&
      (!Array.isArray(entries) ||
        !entries.every((entry) => typeof entry === "string"))
    ) {
      return false;
    }
  }
  if (value.routingRules !== undefined) {
    if (!Array.isArray(value.routingRules)) {
      return false;
    }
    for (const rule of value.routingRules) {
      if (
        !isRecord(rule) ||
        typeof rule.host !== "string" ||
        !isAction(rule.action)
      ) {
        return false;
      }
    }
  }
  return true;
}

function isAction(value: unknown): value is WebbyRouteAction {
  return (
    value === "in_app" ||
    value === "external" ||
    value === "system_auth" ||
    value === "ask" ||
    value === "block"
  );
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}
