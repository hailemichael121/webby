/**
 * Stable machine-readable error codes shared by every Webby adapter.
 *
 * Codes are part of the public contract and must not be renamed silently.
 * New codes require a contract version update and fixture coverage where the
 * failure is produced by URL policy.
 */
export type WebbyErrorCode =
  | "INVALID_URL"
  | "BLOCKED_BY_POLICY"
  | "REQUIRES_SYSTEM_AUTH"
  | "UNSUPPORTED_SCHEME"
  | "NAVIGATION_FAILED"
  | "SSL_ERROR"
  | "NETWORK_OFFLINE"
  | "NAVIGATION_TIMEOUT"
  | "CONFIG_INVALID"
  | "CONFIG_SIGNATURE_INVALID"
  | "UNSUPPORTED_PLATFORM_FEATURE"
  | "SESSION_CLOSED"
  | "VERIFICATION_FAILED";

/** Every public error code in stable declaration order. */
export const WEBBY_ERROR_CODES: readonly WebbyErrorCode[] = Object.freeze([
  "INVALID_URL",
  "BLOCKED_BY_POLICY",
  "REQUIRES_SYSTEM_AUTH",
  "UNSUPPORTED_SCHEME",
  "NAVIGATION_FAILED",
  "SSL_ERROR",
  "NETWORK_OFFLINE",
  "NAVIGATION_TIMEOUT",
  "CONFIG_INVALID",
  "CONFIG_SIGNATURE_INVALID",
  "UNSUPPORTED_PLATFORM_FEATURE",
  "SESSION_CLOSED",
  "VERIFICATION_FAILED",
]);

/**
 * Safe default messages for every error code.
 *
 * These messages are intentionally generic. They never include URLs, page
 * content, credentials, tokens, or provider details.
 */
export const WEBBY_ERROR_MESSAGES: Readonly<
  Record<WebbyErrorCode, string>
> = Object.freeze({
  INVALID_URL: "The link is not a valid URL.",
  BLOCKED_BY_POLICY: "This link is blocked by policy.",
  REQUIRES_SYSTEM_AUTH: "Sign-in must continue outside the embedded browser.",
  UNSUPPORTED_SCHEME: "This link type is not supported.",
  NAVIGATION_FAILED: "The page could not be loaded.",
  SSL_ERROR: "A secure connection could not be established.",
  NETWORK_OFFLINE: "The device is offline.",
  NAVIGATION_TIMEOUT: "The page took too long to load.",
  CONFIG_INVALID: "The Webby configuration is invalid.",
  CONFIG_SIGNATURE_INVALID: "The Webby configuration could not be verified.",
  UNSUPPORTED_PLATFORM_FEATURE: "This feature is not supported on this platform.",
  SESSION_CLOSED: "The Webby session is already closed.",
  VERIFICATION_FAILED: "The session result could not be verified.",
});

/** JSON-safe representation of a `WebbyError`. */
export interface WebbyErrorJSON {
  /** Stable machine-readable error code. */
  readonly code: WebbyErrorCode;
  /** Safe user-facing message. */
  readonly message: string;
}

/**
 * Public error type with a stable code and a safe message.
 *
 * Hosts should branch on `code`, not on message text. Messages supplied by a
 * caller are sanitized to remove control characters and bound to 200 code
 * units so they cannot become an unbounded diagnostic channel.
 */
export class WebbyError extends Error {
  /** Stable machine-readable error code. */
  readonly code: WebbyErrorCode;

  /**
   * Creates a Webby error.
   *
   * @param code Stable error code from the public contract.
   * @param safeMessage Optional message that must not contain sensitive data.
   */
  constructor(code: WebbyErrorCode, safeMessage?: string) {
    super(safeMessage === undefined ? WEBBY_ERROR_MESSAGES[code] : sanitizeMessage(safeMessage, code));
    this.name = "WebbyError";
    this.code = code;
    Object.setPrototypeOf(this, new.target.prototype);
  }

  /** Returns the JSON-safe code and sanitized message. */
  toJSON(): WebbyErrorJSON {
    return { code: this.code, message: this.message };
  }
}

/**
 * Returns true when a value is a Webby error.
 *
 * The guard also recognizes structurally compatible errors restored across
 * JavaScript realms, which is useful for adapter boundaries.
 */
export function isWebbyError(value: unknown): value is WebbyError {
  if (value instanceof WebbyError) {
    return true;
  }
  if (typeof value !== "object" || value === null) {
    return false;
  }
  const candidate = value as { readonly code?: unknown; readonly message?: unknown };
  return (
    typeof candidate.code === "string" &&
    WEBBY_ERROR_CODES.includes(candidate.code as WebbyErrorCode) &&
    typeof candidate.message === "string"
  );
}

function sanitizeMessage(message: string, code: WebbyErrorCode): string {
  const cleaned = message
    .replace(/[\u0000-\u001f\u007f]/gu, " ")
    .replace(/\s+/gu, " ")
    .trim()
    .slice(0, 200);
  return cleaned.length > 0 ? cleaned : WEBBY_ERROR_MESSAGES[code];
}
