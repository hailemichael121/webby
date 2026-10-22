export {
  DEFAULT_POLICY_CONFIG,
  evaluateRedirectChain,
  evaluateUrl,
  POLICY_ACTION_RANK,
} from "./engine.ts";

export {
  MANDATORY_AUTH_POLICY,
  MANDATORY_AUTH_POLICY_VERSION,
  matchMandatoryAuth,
} from "./mandatory-auth.ts";
export type {
  MandatoryAuthEntry,
  MandatoryAuthMatch,
  MandatoryAuthProvider,
} from "./mandatory-auth.ts";

export {
  canonicalizeHostPattern,
  decodePath,
  matchesHostPattern,
  matchesPathPrefix,
  matchesRuleHost,
  normalizePathPrefix,
  normalizeRoutingRule,
} from "./matching.ts";
export type {
  HostPattern,
  NormalizedRoutingRule,
} from "./matching.ts";

export { normalizeUrl } from "./normalize.ts";

export type {
  NormalizeFailure,
  NormalizeResult,
  NormalizeSuccess,
  NormalizedExternalUrl,
  NormalizedHttpsUrl,
  NormalizedUrl,
  PolicyConfig,
  PolicyDecision,
  PolicyMatch,
  PolicyMatchKind,
  PolicyReason,
  RedirectChainResult,
  RedirectHop,
  RoutingRule,
} from "./types.ts";
