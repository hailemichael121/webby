import type { WebbyRouteAction } from "@webby/public-types";

import {
  canonicalizeHostPattern,
  matchesHostPattern,
  matchesPathPrefix,
  matchesRuleHost,
  normalizeRoutingRule,
} from "./matching.ts";
import type {
  HostPattern,
  NormalizedRoutingRule,
} from "./matching.ts";
import { matchMandatoryAuth } from "./mandatory-auth.ts";
import { normalizeUrl } from "./normalize.ts";
import type {
  PolicyConfig,
  PolicyDecision,
  PolicyMatch,
  PolicyReason,
  RedirectChainResult,
  RedirectHop,
} from "./types.ts";

/**
 * Restrictiveness ranking used when multiple routing rules match.
 *
 * Higher values are more restrictive: `block` (5) > `ask` (4) >
 * `system_auth` (3) > `external` (2) > `in_app` (1).
 */
export const POLICY_ACTION_RANK: Readonly<Record<WebbyRouteAction, number>> =
  Object.freeze({
    block: 5,
    ask: 4,
    system_auth: 3,
    external: 2,
    in_app: 1,
  });

/**
 * Fail-closed default policy used when no application configuration exists.
 *
 * HTTPS URLs still pass parsing, but the final default action is `block`.
 * Production integrations should provide a validated configuration from
 * `@webby/config-schema`.
 */
export const DEFAULT_POLICY_CONFIG: PolicyConfig = Object.freeze({
  defaultAction: "block",
  strictAllowlist: false,
  allowlist: Object.freeze([]),
  blocklist: Object.freeze([]),
  routingRules: Object.freeze([]),
});

interface NormalizedPolicy {
  readonly defaultAction: WebbyRouteAction;
  readonly strictAllowlist: boolean;
  readonly allowlist: readonly HostPattern[];
  readonly blocklist: readonly HostPattern[];
  readonly routingRules: readonly NormalizedRoutingRule[];
}

interface RoutingCandidate {
  readonly rule: NormalizedRoutingRule;
  readonly specificity: number;
}

/**
 * Evaluates one URL through the deterministic policy pipeline.
 *
 * Order: parse errors, mandatory authentication, application blocklist,
 * strict allowlist, explicit routing rules, then the default action. A
 * mandatory authentication decision always wins over application config.
 */
export function evaluateUrl(
  url: string,
  config: PolicyConfig = DEFAULT_POLICY_CONFIG,
): PolicyDecision {
  const normalized = normalizeUrl(url);
  if (!normalized.ok) {
    return {
      action: "block",
      normalizedUrl: null,
      reason: normalized.reason,
      matchedRule: { id: "url_parser", kind: "parse" },
      errorCode: normalized.errorCode,
    };
  }

  if (normalized.value.kind === "external") {
    return {
      action: "external",
      normalizedUrl: normalized.value.url,
      reason: "special_scheme_handoff",
      matchedRule: {
        id: `scheme:${normalized.value.scheme}`,
        kind: "special_scheme",
      },
    };
  }

  const target = normalized.value;
  const policy = normalizePolicy(config);

  const mandatory = matchMandatoryAuth(target.host, target.path);
  if (mandatory !== null) {
    return {
      action: "system_auth",
      normalizedUrl: target.url,
      reason: "mandatory_auth",
      matchedRule: { id: mandatory.id, kind: "mandatory_auth" },
    };
  }

  const blocklistMatch = policy.blocklist.find((pattern) =>
    matchesHostPattern(target.host, pattern)
  );
  if (blocklistMatch !== undefined) {
    return blocked(
      "blocklist",
      {
        id: `blocklist:${formatPattern(blocklistMatch)}`,
        kind: "blocklist",
      },
    );
  }

  if (policy.strictAllowlist) {
    const allowed = policy.allowlist.some((pattern) =>
      matchesHostPattern(target.host, pattern)
    );
    if (!allowed) {
      return blocked("strict_allowlist", {
        id: "strict_allowlist",
        kind: "allowlist",
      });
    }
  }

  const routingCandidate = findRoutingCandidate(target.host, target.path, policy);
  if (routingCandidate !== null) {
    const { rule } = routingCandidate;
    const matchedRule: PolicyMatch = { id: rule.id, kind: "routing" };
    if (rule.action === "block") {
      return blocked("routing_rule", matchedRule);
    }
    return {
      action: rule.action,
      normalizedUrl: target.url,
      reason: "routing_rule",
      matchedRule,
    };
  }

  if (policy.defaultAction === "block") {
    return blocked("default_action", {
      id: "default",
      kind: "default",
    });
  }
  return {
    action: policy.defaultAction,
    normalizedUrl: target.url,
    reason: "default_action",
    matchedRule: { id: "default", kind: "default" },
  };
}

/**
 * Re-evaluates every redirect hop and returns the final decision plus hops.
 *
 * Evaluation stops at the first decision that is not `in_app` because a
 * blocked, external, authentication, or ask decision must not be bypassed by
 * later redirect targets. A relative or malformed redirect target blocks the
 * chain.
 */
export function evaluateRedirectChain(
  startUrl: string,
  redirectTargets: readonly string[],
  config: PolicyConfig = DEFAULT_POLICY_CONFIG,
): RedirectChainResult {
  const hops: RedirectHop[] = [];
  const urls = [startUrl, ...redirectTargets];

  for (const url of urls) {
    const decision = evaluateUrl(url, config);
    hops.push({ url, decision });
    if (decision.action !== "in_app") {
      break;
    }
  }

  const finalHop = hops[hops.length - 1];
  if (finalHop === undefined) {
    const fallback = evaluateUrl(startUrl, config);
    hops.push({ url: startUrl, decision: fallback });
    return {
      startUrl,
      hops,
      finalDecision: fallback,
    };
  }

  return {
    startUrl,
    hops,
    finalDecision: finalHop.decision,
  };
}

function normalizePolicy(config: PolicyConfig): NormalizedPolicy {
  const source = typeof config === "object" && config !== null
    ? config
    : DEFAULT_POLICY_CONFIG;
  const defaultAction = isPolicyAction(source.defaultAction)
    ? source.defaultAction
    : "block";

  const allowlist = normalizePatterns(source.allowlist);
  const blocklist = normalizePatterns(source.blocklist);
  const routingRules = Array.isArray(source.routingRules)
    ? source.routingRules.flatMap((rule, index) => {
      const normalized = normalizeRoutingRule(rule, index);
      return normalized === null ? [] : [normalized];
    })
    : [];

  return {
    defaultAction,
    strictAllowlist: source.strictAllowlist === true,
    allowlist,
    blocklist,
    routingRules,
  };
}

function normalizePatterns(input: unknown): readonly HostPattern[] {
  if (!Array.isArray(input)) {
    return [];
  }
  const patterns: HostPattern[] = [];
  for (const entry of input) {
    const pattern = canonicalizeHostPattern(entry);
    if (pattern !== null) {
      patterns.push(pattern);
    }
  }
  return patterns;
}

function findRoutingCandidate(
  host: string,
  path: string,
  policy: NormalizedPolicy,
): RoutingCandidate | null {
  let best: RoutingCandidate | null = null;

  for (const rule of policy.routingRules) {
    if (!matchesRuleHost(host, rule)) {
      continue;
    }
    if (
      rule.pathPrefix !== null &&
      !matchesPathPrefix(path, rule.pathPrefix)
    ) {
      continue;
    }

    const specificity =
      (rule.pathPrefix === null ? 0 : rule.pathPrefix.length * 2) +
      (host === rule.host ? 1 : 0);
    const candidate: RoutingCandidate = { rule, specificity };

    if (best === null) {
      best = candidate;
      continue;
    }

    const candidateRank = POLICY_ACTION_RANK[rule.action];
    const bestRank = POLICY_ACTION_RANK[best.rule.action];
    if (
      candidateRank > bestRank ||
      (candidateRank === bestRank && specificity > best.specificity)
    ) {
      best = candidate;
    }
  }

  return best;
}

function blocked(reason: PolicyReason, matchedRule: PolicyMatch): PolicyDecision {
  return {
    action: "block",
    normalizedUrl: null,
    reason,
    matchedRule,
    errorCode: "BLOCKED_BY_POLICY",
  };
}

function formatPattern(pattern: HostPattern): string {
  return pattern.wildcard ? `*.${pattern.host}` : pattern.host;
}

function isPolicyAction(value: unknown): value is WebbyRouteAction {
  return (
    value === "in_app" ||
    value === "external" ||
    value === "system_auth" ||
    value === "ask" ||
    value === "block"
  );
}
