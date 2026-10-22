import type { RoutingRule } from "./types.ts";

/** Internal normalized host pattern. */
export interface HostPattern {
  /** Canonical lowercase host or wildcard base without the `*.` prefix. */
  readonly host: string;
  /** True for an explicit `*.subdomain` pattern. */
  readonly wildcard: boolean;
}

/** Internal normalized routing rule. */
export interface NormalizedRoutingRule {
  /** Stable identifier used in decisions. */
  readonly id: string;
  /** Canonical host or wildcard base. */
  readonly host: string;
  /** True when the rule uses an explicit `*.` wildcard. */
  readonly wildcard: boolean;
  /** Whether the bare host is included in subdomain matching. */
  readonly includeSubdomains: boolean;
  /** Decoded path prefix, or null when the rule matches every path. */
  readonly pathPrefix: string | null;
  /** Configured action. */
  readonly action: RoutingRule["action"];
  /** Original declaration index for deterministic tie-breaking. */
  readonly index: number;
}

/**
 * Canonicalizes a configured host pattern through WHATWG URL.
 *
 * Accepts exact hosts and explicit `*.subdomain` wildcards. Returns null for
 * malformed entries, schemes, paths, userinfo, ports, or ambiguous wildcards.
 * Invalid entries never grant access.
 */
export function canonicalizeHostPattern(input: unknown): HostPattern | null {
  if (typeof input !== "string") {
    return null;
  }
  let value = input.trim().toLowerCase();
  if (value.length === 0) {
    return null;
  }

  let wildcard = false;
  if (value.startsWith("*.")) {
    wildcard = true;
    value = value.slice(2);
  }
  if (value.length === 0 || value.includes("*")) {
    return null;
  }
  if (/[/\\?#@:]/u.test(value)) {
    return null;
  }

  value = value.replace(/\.+$/u, "");
  if (value.length === 0) {
    return null;
  }

  try {
    const parsed = new URL(`https://${value}/`);
    if (
      parsed.pathname !== "/" ||
      parsed.search !== "" ||
      parsed.hash !== "" ||
      parsed.hostname.length === 0
    ) {
      return null;
    }
    const host = parsed.hostname.replace(/\.+$/u, "");
    if (host.length === 0) {
      return null;
    }
    return { host, wildcard };
  } catch {
    return null;
  }
}

/**
 * Tests a canonical host against an exact or `*.subdomain` pattern.
 *
 * Wildcards match strict subdomains only. They never match the apex host and
 * they never perform raw string-suffix matching.
 */
export function matchesHostPattern(host: string, pattern: HostPattern): boolean {
  if (pattern.wildcard) {
    return host !== pattern.host && host.endsWith(`.${pattern.host}`);
  }
  return host === pattern.host;
}

/** Normalizes an application routing rule, returning null when invalid. */
export function normalizeRoutingRule(
  rule: RoutingRule,
  index: number,
): NormalizedRoutingRule | null {
  if (typeof rule !== "object" || rule === null) {
    return null;
  }
  if (
    rule.action !== "in_app" &&
    rule.action !== "external" &&
    rule.action !== "system_auth" &&
    rule.action !== "ask" &&
    rule.action !== "block"
  ) {
    return null;
  }

  const pattern = canonicalizeHostPattern(rule.host);
  if (pattern === null) {
    return null;
  }

  const pathPrefix =
    rule.pathPrefix === undefined ? null : normalizePathPrefix(rule.pathPrefix);
  if (rule.pathPrefix !== undefined && pathPrefix === null) {
    return null;
  }

  const id =
    typeof rule.id === "string" && rule.id.trim().length > 0
      ? rule.id.trim()
      : `routing[${index}]`;

  return {
    id,
    host: pattern.host,
    wildcard: pattern.wildcard,
    includeSubdomains: rule.includeSubdomains === true,
    pathPrefix,
    action: rule.action,
    index,
  };
}

/**
 * Tests whether a routing rule host selector matches a canonical host.
 *
 * `includeSubdomains` includes the bare host. An explicit `*.` wildcard is
 * always strict and excludes the apex.
 */
export function matchesRuleHost(
  host: string,
  rule: Pick<NormalizedRoutingRule, "host" | "wildcard" | "includeSubdomains">,
): boolean {
  if (rule.wildcard) {
    return host !== rule.host && host.endsWith(`.${rule.host}`);
  }
  if (rule.includeSubdomains) {
    return host === rule.host || host.endsWith(`.${rule.host}`);
  }
  return host === rule.host;
}

/** Normalizes a path prefix by decoding it and requiring a leading slash. */
export function normalizePathPrefix(input: unknown): string | null {
  if (typeof input !== "string") {
    return null;
  }
  const trimmed = input.trim();
  if (!trimmed.startsWith("/") || /[\u0000-\u001f\u007f]/u.test(trimmed)) {
    return null;
  }
  try {
    return decodeURIComponent(trimmed);
  } catch {
    return null;
  }
}

/**
 * Tests a decoded or encoded pathname against a segment-aware prefix.
 *
 * `/news` matches `/news`, `/news/42`, and `/news?x` (pathname excludes the
 * query) but not `/newsletter`. A prefix ending in `/` uses a plain prefix
 * match. The pathname is decoded before comparison to prevent percent-encoded
 * bypasses.
 */
export function matchesPathPrefix(pathname: string, prefix: string): boolean {
  const path = decodePath(pathname);
  if (prefix === "/") {
    return true;
  }
  if (!path.startsWith(prefix)) {
    return false;
  }
  if (path.length === prefix.length || prefix.endsWith("/")) {
    return true;
  }
  return path.charAt(prefix.length) === "/";
}

/** Decodes a pathname once, falling back to the original on invalid input. */
export function decodePath(pathname: string): string {
  try {
    return decodeURIComponent(pathname);
  } catch {
    return pathname;
  }
}
