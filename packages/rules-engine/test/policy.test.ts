import assert from "node:assert/strict";
import test from "node:test";

import {
  DEFAULT_POLICY_CONFIG,
  evaluateRedirectChain,
  evaluateUrl,
  POLICY_ACTION_RANK,
} from "../src/index.ts";

const ALLOW_EXAMPLE = {
  defaultAction: "in_app",
  strictAllowlist: true,
  allowlist: ["example.com"],
} as const;

test("action restrictiveness ranking is explicit and ordered", () => {
  assert.deepEqual(POLICY_ACTION_RANK, {
    block: 5,
    ask: 4,
    system_auth: 3,
    external: 2,
    in_app: 1,
  });
});

test("default policy fails closed", () => {
  const decision = evaluateUrl("https://example.com/");
  assert.equal(decision.action, "block");
  assert.equal(decision.reason, "default_action");
  assert.equal(decision.normalizedUrl, null);
  assert.equal(decision.errorCode, "BLOCKED_BY_POLICY");
  assert.equal(DEFAULT_POLICY_CONFIG.defaultAction, "block");
});

test("exact allowlist and blocklist matching never use string suffixes", () => {
  assert.equal(
    evaluateUrl("https://example.com/path", ALLOW_EXAMPLE).action,
    "in_app",
  );
  for (const url of [
    "https://example.com.attacker.invalid/",
    "https://notexample.com/",
    "https://badexample.com/",
    "https://example.com@attacker.invalid/",
  ]) {
    const decision = evaluateUrl(url, ALLOW_EXAMPLE);
    assert.equal(decision.action, "block", `must block lookalike: ${url}`);
  }
});

test("explicit wildcard matches subdomains but never the apex or lookalikes", () => {
  const config = {
    defaultAction: "in_app",
    strictAllowlist: true,
    allowlist: ["*.example.com"],
  } as const;

  assert.equal(evaluateUrl("https://news.example.com/", config).action, "in_app");
  assert.equal(
    evaluateUrl("https://deep.news.example.com/", config).action,
    "in_app",
  );
  assert.equal(evaluateUrl("https://example.com/", config).action, "block");
  assert.equal(evaluateUrl("https://badexample.com/", config).action, "block");
});

test("configuration host patterns normalize case and trailing dots", () => {
  const allow = {
    defaultAction: "in_app",
    strictAllowlist: true,
    allowlist: ["EXAMPLE.COM.", "*.BLOCKED.EXAMPLE.", "BLOCKED.EXAMPLE."],
    blocklist: ["BLOCKED.EXAMPLE."],
  } as const;

  assert.equal(evaluateUrl("https://EXAMPLE.COM./path", allow).action, "in_app");
  assert.equal(
    evaluateUrl("https://blocked.example./", allow).action,
    "block",
  );
  assert.equal(
    evaluateUrl("https://sub.blocked.example/", allow).action,
    "in_app",
  );
});

test("blocklist wins over allowlist and routing", () => {
  const decision = evaluateUrl("https://example.com/admin", {
    defaultAction: "in_app",
    strictAllowlist: true,
    allowlist: ["example.com"],
    blocklist: ["example.com"],
    routingRules: [
      { id: "admin-in-app", host: "example.com", pathPrefix: "/admin", action: "in_app" },
    ],
  });
  assert.equal(decision.action, "block");
  assert.equal(decision.reason, "blocklist");
  assert.equal(decision.matchedRule?.kind, "blocklist");
  assert.equal(decision.matchedRule?.id, "blocklist:example.com");
});

test("strict allowlist refusal happens before routing", () => {
  const decision = evaluateUrl("https://other.example/", {
    defaultAction: "in_app",
    strictAllowlist: true,
    allowlist: ["example.com"],
    routingRules: [
      { id: "other", host: "other.example", action: "in_app" },
    ],
  });
  assert.equal(decision.action, "block");
  assert.equal(decision.reason, "strict_allowlist");
  assert.equal(decision.matchedRule?.kind, "allowlist");
});

test("routing rules support includeSubdomains and path prefixes", () => {
  const config = {
    defaultAction: "external",
    routingRules: [
      {
        id: "news-subdomains",
        host: "example.com",
        includeSubdomains: true,
        pathPrefix: "/news",
        action: "in_app",
      },
    ],
  } as const;

  assert.equal(
    evaluateUrl("https://example.com/news/1", config).action,
    "in_app",
  );
  assert.equal(
    evaluateUrl("https://www.example.com/news/1", config).action,
    "in_app",
  );
  assert.equal(
    evaluateUrl("https://www.example.com/newsletter", config).action,
    "external",
  );
  assert.equal(
    evaluateUrl("https://www.example.com/other", config).action,
    "external",
  );
  assert.equal(
    evaluateUrl("https://notexample.com/news/1", config).action,
    "external",
  );
});

test("path prefixes are decoded and segment-aware", () => {
  const config = {
    defaultAction: "in_app",
    routingRules: [
      { id: "admin", host: "example.com", pathPrefix: "/admin", action: "block" },
    ],
  } as const;

  assert.equal(
    evaluateUrl("https://example.com/admin/users", config).action,
    "block",
  );
  assert.equal(evaluateUrl("https://example.com/ad%6din", config).action, "block");
  assert.equal(
    evaluateUrl("https://example.com/administrator", config).action,
    "in_app",
  );
  assert.equal(evaluateUrl("https://example.com/Admin", config).action, "in_app");
});

test("most restrictive routing rule wins with deterministic tie-breaking", () => {
  const config = {
    defaultAction: "in_app",
    routingRules: [
      { id: "allow", host: "example.com", pathPrefix: "/private", action: "in_app" },
      { id: "external", host: "example.com", pathPrefix: "/private", action: "external" },
      { id: "ask", host: "example.com", pathPrefix: "/private", action: "ask" },
      { id: "block", host: "example.com", pathPrefix: "/private", action: "block" },
    ],
  } as const;

  const decision = evaluateUrl("https://example.com/private/data", config);
  assert.equal(decision.action, "block");
  assert.equal(decision.reason, "routing_rule");
  assert.equal(decision.matchedRule?.id, "block");

  const askDecision = evaluateUrl("https://example.com/private", {
    defaultAction: "in_app",
    routingRules: [
      { id: "in-app", host: "example.com", pathPrefix: "/private", action: "in_app" },
      { id: "ask", host: "example.com", pathPrefix: "/private", action: "ask" },
      { id: "external", host: "example.com", pathPrefix: "/private", action: "external" },
    ],
  });
  assert.equal(askDecision.action, "ask");
  assert.equal(askDecision.matchedRule?.id, "ask");
});

test("mandatory authentication cannot be overridden by config", () => {
  const decision = evaluateUrl(
    "https://accounts.google.com/o/oauth2/v2/auth?client_id=demo",
    {
      defaultAction: "in_app",
      strictAllowlist: true,
      allowlist: ["example.com"],
      blocklist: ["accounts.google.com"],
      routingRules: [
        {
          id: "force-in-app",
          host: "accounts.google.com",
          pathPrefix: "/o/oauth2",
          action: "in_app",
        },
      ],
    },
  );
  assert.equal(decision.action, "system_auth");
  assert.equal(decision.reason, "mandatory_auth");
  assert.equal(decision.matchedRule?.kind, "mandatory_auth");
  assert.ok(decision.normalizedUrl?.startsWith("https://accounts.google.com/"));
});

test("special schemes are always external handoffs and never in-app", () => {
  for (const url of [
    "mailto:user@example.com",
    "tel:+15551234567",
    "sms:+15551234567?body=Hello",
  ]) {
    const decision = evaluateUrl(url, {
      defaultAction: "block",
      strictAllowlist: true,
      allowlist: [],
    });
    assert.equal(decision.action, "external", `special scheme must hand off: ${url}`);
    assert.equal(decision.reason, "special_scheme_handoff");
    assert.equal(decision.errorCode, undefined);
    assert.notEqual(decision.normalizedUrl, null);
  }
});

test("cleartext HTTP and malformed URLs block before routing", () => {
  const config = {
    defaultAction: "in_app",
    routingRules: [
      { id: "all", host: "example.com", action: "in_app" },
    ],
  } as const;

  const http = evaluateUrl("http://example.com/", config);
  assert.equal(http.action, "block");
  assert.equal(http.reason, "cleartext_http");

  const malformed = evaluateUrl("https://example.com/%zz", config);
  assert.equal(malformed.action, "block");
  assert.equal(malformed.reason, "invalid_url");
  assert.equal(malformed.errorCode, "INVALID_URL");
});

test("nonstandard HTTPS ports block before routing", () => {
  const decision = evaluateUrl("https://example.com:8443/", ALLOW_EXAMPLE);
  assert.equal(decision.action, "block");
  assert.equal(decision.reason, "nonstandard_port");
  assert.equal(decision.normalizedUrl, null);
});

test("redirect chains re-evaluate each hop and stop at a non-in-app decision", () => {
  const allowed = evaluateRedirectChain(
    "https://example.com/start",
    ["https://example.com/middle", "https://example.com/end"],
    ALLOW_EXAMPLE,
  );
  assert.equal(allowed.finalDecision.action, "in_app");
  assert.equal(allowed.hops.length, 3);
  assert.equal(allowed.finalDecision.normalizedUrl, "https://example.com/end");

  const blocked = evaluateRedirectChain(
    "https://example.com/start",
    ["https://attacker.invalid/final", "https://example.com/never"],
    ALLOW_EXAMPLE,
  );
  assert.equal(blocked.finalDecision.action, "block");
  assert.equal(blocked.finalDecision.reason, "strict_allowlist");
  assert.equal(blocked.hops.length, 2);
  assert.equal(blocked.hops[1]?.url, "https://attacker.invalid/final");

  const auth = evaluateRedirectChain(
    "https://example.com/start",
    ["https://appleid.apple.com/auth/authorize"],
    ALLOW_EXAMPLE,
  );
  assert.equal(auth.finalDecision.action, "system_auth");
  assert.equal(auth.finalDecision.reason, "mandatory_auth");
  assert.equal(auth.hops.length, 2);
});

test("redirect chains stop on external and ask decisions", () => {
  const external = evaluateRedirectChain(
    "https://example.com/start",
    ["tel:+15551234567", "https://example.com/never"],
    ALLOW_EXAMPLE,
  );
  assert.equal(external.finalDecision.action, "external");
  assert.equal(external.hops.length, 2);

  const ask = evaluateRedirectChain(
    "https://example.com/start",
    ["https://example.com/ask", "https://example.com/never"],
    {
      defaultAction: "in_app",
      routingRules: [
        { id: "ask", host: "example.com", pathPrefix: "/ask", action: "ask" },
      ],
    },
  );
  assert.equal(ask.finalDecision.action, "ask");
  assert.equal(ask.hops.length, 2);
});

test("a malformed redirect target blocks the chain", () => {
  const result = evaluateRedirectChain(
    "https://example.com/start",
    ["/relative-target", "https://example.com/never"],
    ALLOW_EXAMPLE,
  );
  assert.equal(result.finalDecision.action, "block");
  assert.equal(result.finalDecision.reason, "invalid_url");
  assert.equal(result.hops.length, 2);
});
