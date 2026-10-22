import { decodePath } from "./matching.ts";

/**
 * Version of the built-in mandatory authentication policy.
 *
 * Bump this whenever provider endpoints are added or removed. The policy is
 * modular so native engines can compare versions, but it is never removable
 * or overridable by application or remote configuration.
 */
export const MANDATORY_AUTH_POLICY_VERSION = "1.0.0";

/** Restricted identity providers covered by the mandatory policy. */
export type MandatoryAuthProvider = "google" | "apple" | "facebook";

/** One explicit host plus path-prefix authentication endpoint entry. */
export interface MandatoryAuthEntry {
  /** Stable identifier for decisions and diagnostics. */
  readonly id: string;
  /** Restricted provider family. */
  readonly provider: MandatoryAuthProvider;
  /** Exact canonical host. */
  readonly host: string;
  /** Lowercase path prefix matched on a segment boundary. */
  readonly pathPrefix: string;
}

/** Match returned when a URL belongs to a restricted authentication flow. */
export interface MandatoryAuthMatch {
  /** Stable identifier of the matched endpoint entry. */
  readonly id: string;
  /** Restricted provider family. */
  readonly provider: MandatoryAuthProvider;
  /** Matched canonical host. */
  readonly host: string;
  /** Matched lowercase path prefix. */
  readonly pathPrefix: string;
}

const GOOGLE_HOSTS: readonly string[] = [
  "accounts.google.com",
  "accounts.google.co.uk",
  "accounts.google.ca",
  "accounts.google.com.au",
  "accounts.google.de",
  "accounts.google.fr",
  "accounts.google.co.in",
  "accounts.google.co.jp",
  "accounts.google.com.br",
];

const GOOGLE_PATH_PREFIXES: readonly string[] = [
  "/o/oauth2",
  "/o/saml2",
  "/signin",
  "/v3/signin",
  "/servicelogin",
  "/accountchooser",
  "/checkcookie",
  "/gsi",
];

const YOUTUBE_AUTH_HOSTS: readonly string[] = ["accounts.youtube.com"];
const YOUTUBE_AUTH_PATH_PREFIXES: readonly string[] = [
  "/accounts",
  "/signin",
  "/servicelogin",
];

const APPLE_HOSTS: readonly string[] = [
  "appleid.apple.com",
  "idmsa.apple.com",
];

const APPLE_PATH_PREFIXES: readonly string[] = [
  "/auth",
  "/sign-in",
  "/appleauth",
  "/idmsa",
];

const FACEBOOK_OAUTH_VERSIONS: readonly string[] = Array.from(
  { length: 25 },
  (_, index) => `/v${index + 1}.0/dialog/oauth`,
);

const FACEBOOK_PATH_PREFIXES: readonly string[] = [
  "/dialog/oauth",
  "/login",
  "/login.php",
  "/checkpoint/block",
  ...FACEBOOK_OAUTH_VERSIONS,
];

const FACEBOOK_HOSTS: readonly string[] = [
  "facebook.com",
  "www.facebook.com",
  "m.facebook.com",
  "web.facebook.com",
];

const FACEBOOK_GRAPH_HOSTS: readonly string[] = ["graph.facebook.com"];
const FACEBOOK_GRAPH_PATH_PREFIXES: readonly string[] = [
  "/oauth",
  ...FACEBOOK_OAUTH_VERSIONS,
];

/**
 * Built-in explicit restricted-authentication endpoint table.
 *
 * Entries are host plus path-prefix pairs. Application configuration cannot
 * remove, reorder, or override them.
 */
export const MANDATORY_AUTH_POLICY: readonly MandatoryAuthEntry[] = Object.freeze([
  ...buildEntries("google", GOOGLE_HOSTS, GOOGLE_PATH_PREFIXES),
  ...buildEntries("google", YOUTUBE_AUTH_HOSTS, YOUTUBE_AUTH_PATH_PREFIXES),
  ...buildEntries("apple", APPLE_HOSTS, APPLE_PATH_PREFIXES),
  ...buildEntries("facebook", FACEBOOK_HOSTS, FACEBOOK_PATH_PREFIXES),
  ...buildEntries("facebook", FACEBOOK_GRAPH_HOSTS, FACEBOOK_GRAPH_PATH_PREFIXES),
]);

/**
 * Returns the mandatory authentication entry for a canonical host and path.
 *
 * Matching is exact on host, ignores a trailing host dot defensively, decodes
 * the path once, lowercases it for provider stability, and requires path
 * prefixes to end on a segment boundary.
 */
export function matchMandatoryAuth(
  host: string,
  pathname: string,
): MandatoryAuthMatch | null {
  const normalizedHost = host.toLowerCase().replace(/\.+$/u, "");
  const normalizedPath = decodePath(pathname).toLowerCase();

  for (const entry of MANDATORY_AUTH_POLICY) {
    if (entry.host !== normalizedHost) {
      continue;
    }
    if (!matchesAuthPath(normalizedPath, entry.pathPrefix)) {
      continue;
    }
    return {
      id: entry.id,
      provider: entry.provider,
      host: entry.host,
      pathPrefix: entry.pathPrefix,
    };
  }
  return null;
}

function buildEntries(
  provider: MandatoryAuthProvider,
  hosts: readonly string[],
  pathPrefixes: readonly string[],
): readonly MandatoryAuthEntry[] {
  const entries: MandatoryAuthEntry[] = [];
  for (const host of hosts) {
    for (const pathPrefix of pathPrefixes) {
      entries.push(
        Object.freeze({
          id: `${provider}:${host}${pathPrefix.replace(/[^a-z0-9]+/gu, "-")}`,
          provider,
          host,
          pathPrefix,
        }),
      );
    }
  }
  return entries;
}

function matchesAuthPath(pathname: string, prefix: string): boolean {
  if (!pathname.startsWith(prefix)) {
    return false;
  }
  if (pathname.length === prefix.length || prefix.endsWith("/")) {
    return true;
  }
  return pathname.charAt(prefix.length) === "/";
}
