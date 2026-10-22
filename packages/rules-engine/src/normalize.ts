import type { WebbyErrorCode } from "@webby/public-types";

import type {
  NormalizeResult,
  NormalizedExternalUrl,
  NormalizedHttpsUrl,
  PolicyReason,
} from "./types.ts";

const EXTERNAL_SCHEMES = new Set(["mailto", "tel", "sms"]);
const INVALID_PERCENT = /%(?![0-9A-Fa-f]{2})/u;
const FORBIDDEN_TEXT = /[\s\u0000-\u001f\u007f]/u;
const ABSOLUTE_SCHEME = /^([A-Za-z][A-Za-z0-9+.-]*):/u;

/**
 * Parses and canonicalizes a candidate URL.
 *
 * HTTPS is the only in-app scheme. Cleartext HTTP, userinfo, nonstandard
 * HTTPS ports, malformed percent escapes, missing hosts, and unsupported
 * schemes fail closed. `mailto:`, `tel:`, and `sms:` are validated as
 * hostless external handoffs and can never be selected for in-app loading.
 */
export function normalizeUrl(input: string): NormalizeResult {
  if (typeof input !== "string") {
    return failure("INVALID_URL", "invalid_url");
  }

  const trimmed = input.trim();
  if (trimmed.length === 0) {
    return failure("INVALID_URL", "invalid_url");
  }
  if (FORBIDDEN_TEXT.test(trimmed) || INVALID_PERCENT.test(trimmed)) {
    return failure("INVALID_URL", "invalid_url");
  }

  const schemeMatch = ABSOLUTE_SCHEME.exec(trimmed);
  if (schemeMatch === null) {
    return failure("INVALID_URL", "invalid_url");
  }
  const scheme = schemeMatch[1]?.toLowerCase();
  if (scheme === undefined) {
    return failure("INVALID_URL", "invalid_url");
  }

  if (scheme === "http" || scheme === "https") {
    return normalizeWebUrl(trimmed, scheme);
  }
  if (EXTERNAL_SCHEMES.has(scheme)) {
    return normalizeExternalUrl(trimmed, scheme as "mailto" | "tel" | "sms");
  }
  return failure("UNSUPPORTED_SCHEME", "unsupported_scheme");
}

function normalizeWebUrl(
  input: string,
  scheme: "http" | "https",
): NormalizeResult {
  const authorityMatch = /^https?:\/\/([^/?#\\]*)/iu.exec(input);
  const authority = authorityMatch?.[1];
  if (authority === undefined || authority.length === 0) {
    return failure("INVALID_URL", "invalid_url");
  }
  if (input.includes("\\") || authority.includes("@") || /%40/iu.test(authority)) {
    return failure("INVALID_URL", "invalid_url");
  }

  let parsed: URL;
  try {
    parsed = new URL(input);
  } catch {
    return failure("INVALID_URL", "invalid_url");
  }

  if (
    parsed.protocol !== `${scheme}:` ||
    parsed.username.length > 0 ||
    parsed.password.length > 0
  ) {
    return failure("INVALID_URL", "invalid_url");
  }

  const host = parsed.hostname.replace(/\.+$/u, "");
  if (host.length === 0) {
    return failure("INVALID_URL", "invalid_url");
  }
  if (host !== parsed.hostname) {
    try {
      parsed.hostname = host;
    } catch {
      return failure("INVALID_URL", "invalid_url");
    }
  }

  if (scheme === "http") {
    return failure("BLOCKED_BY_POLICY", "cleartext_http");
  }
  if (parsed.port !== "") {
    return failure("BLOCKED_BY_POLICY", "nonstandard_port");
  }

  const normalized: NormalizedHttpsUrl = {
    kind: "https",
    url: parsed.href,
    host,
    path: parsed.pathname,
  };
  return { ok: true, value: normalized };
}

function normalizeExternalUrl(
  input: string,
  scheme: "mailto" | "tel" | "sms",
): NormalizeResult {
  const separator = input.indexOf(":");
  const destination = input.slice(separator + 1);
  if (destination.length === 0 || destination.startsWith("?") || destination.startsWith("#")) {
    return failure("INVALID_URL", "invalid_url");
  }

  let parsed: URL;
  try {
    parsed = new URL(input);
  } catch {
    return failure("INVALID_URL", "invalid_url");
  }
  if (
    parsed.protocol !== `${scheme}:` ||
    parsed.hostname.length > 0 ||
    parsed.username.length > 0 ||
    parsed.password.length > 0 ||
    parsed.pathname.length === 0
  ) {
    return failure("INVALID_URL", "invalid_url");
  }

  const normalized: NormalizedExternalUrl = {
    kind: "external",
    scheme,
    url: parsed.href,
  };
  return { ok: true, value: normalized };
}

function failure(
  errorCode: WebbyErrorCode,
  reason: PolicyReason,
): NormalizeResult {
  return { ok: false, errorCode, reason };
}
