import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

import {
  applyEligibleRemoteOverrides,
  configSchema,
  parseConfigOrFallback,
  resolveEffectiveConfig,
  SAFE_DEFAULT_CONFIG,
  validateConfig,
} from "../src/index.ts";
test("a complete schemaVersion 1 configuration validates", () => {
  const result = validateConfig(validInput());
  assert.equal(result.ok, true);
  if (!result.ok) {
    return;
  }
  assert.equal(result.config.schemaVersion, 1);
  assert.equal(result.config.rules.defaultAction, "in_app");
  assert.deepEqual(result.config.rules.allowlist, ["example.com", "*.news.example"]);
  assert.equal(result.config.rules.routingRules[0]?.id, "news");
  assert.equal(result.config.theme.accent, "#8B84FF");
  assert.equal(result.config.analytics.enabled, false);
});

test("the fail-closed default config itself satisfies the schema", () => {
  const result = validateConfig(SAFE_DEFAULT_CONFIG);
  assert.equal(result.ok, true);
  if (result.ok) {
    assert.deepEqual(result.config, SAFE_DEFAULT_CONFIG);
  }
});

test("validation fills safe appearance defaults without mutating input", () => {
  const input = { schemaVersion: 1 };
  const result = validateConfig(input);
  assert.equal(result.ok, true);
  assert.deepEqual(input, { schemaVersion: 1 });
  if (!result.ok) {
    return;
  }
  assert.equal(result.config.rules.defaultAction, "block");
  assert.equal(result.config.rules.strictAllowlist, true);
  assert.deepEqual(result.config.rules.allowlist, []);
  assert.equal(result.config.theme.preset, "webby");
  assert.equal(result.config.toolbar.close, true);
  assert.equal(result.config.analytics.enabled, false);
});

test("unknown keys are rejected at every security-sensitive level", () => {
  const cases: readonly unknown[] = [
    { schemaVersion: 1, backdoor: true },
    { schemaVersion: 1, rules: { allowlist: ["example.com"], backdoor: true } },
    {
      schemaVersion: 1,
      rules: {
        routingRules: [
          { host: "example.com", action: "in_app", bypass: true },
        ],
      },
    },
    { schemaVersion: 1, theme: { accent: "#8B84FF", hidden: true } },
  ];
  for (const input of cases) {
    const result = validateConfig(input);
    assert.equal(result.ok, false, `unknown keys must fail: ${JSON.stringify(input)}`);
    if (!result.ok) {
      assert.ok(result.errors.length > 0);
    }
  }
});

test("host pattern validation rejects schemes, paths, userinfo, and ports", () => {
  const entries = [
    "https://example.com",
    "javascript:alert(1)",
    "example.com/path",
    "user@example.com",
    "example.com:443",
    "*.example.com/path",
    "example..com",
    "-example.com",
  ];
  for (const entry of entries) {
    const result = validateConfig({
      schemaVersion: 1,
      rules: { allowlist: [entry] },
    });
    assert.equal(result.ok, false, `invalid host pattern must fail: ${entry}`);
  }
});

test("enums and numeric ranges are enforced", () => {
  const cases: readonly unknown[] = [
    { schemaVersion: 1, theme: { mode: "sepia" } },
    { schemaVersion: 1, theme: { preset: "unknown" } },
    { schemaVersion: 1, theme: { accent: "red" } },
    { schemaVersion: 1, theme: { cornerRadius: 49 } },
    { schemaVersion: 1, theme: { glassIntensity: 1.5 } },
    { schemaVersion: 1, gadget: { visiblePortion: 0.01 } },
    { schemaVersion: 1, gadget: { tiltDegrees: 13 } },
    { schemaVersion: 1, timer: { requiredSeconds: -1 } },
    { schemaVersion: 1, timer: { requiredSeconds: 1.5 } },
    { schemaVersion: 1, timer: { mode: "attention" } },
    { schemaVersion: 1, session: { mode: "shared" } },
    { schemaVersion: 1, analytics: { events: ["page_content"] } },
    { schemaVersion: 1, errors: { mode: "remote" } },
  ];
  for (const input of cases) {
    const result = validateConfig(input);
    assert.equal(result.ok, false, `invalid value must fail: ${JSON.stringify(input)}`);
  }
});

test("missing or invalid local configuration falls back fail-closed", () => {
  for (const input of [undefined, null, {}, { schemaVersion: 2 }, "invalid", () => undefined]) {
    const result = parseConfigOrFallback(input);
    assert.equal(result.usedFallback, true);
    assert.ok(result.errors.length > 0);
    assert.equal(result.config.rules.defaultAction, "block");
    assert.equal(result.config.rules.strictAllowlist, true);
    assert.deepEqual(result.config.rules.allowlist, []);
    assert.equal(result.config.theme.accent, "#8B84FF");
    assert.notEqual(result.config, SAFE_DEFAULT_CONFIG);
    assert.equal(result.config.analytics.enabled, false);
  }
});

test("remote analytics enablement requires explicit consent", () => {
  const local = validInput();
  const remote = {
    schemaVersion: 1,
    analytics: { enabled: true },
  };

  const denied = resolveEffectiveConfig(local, remote);
  assert.equal(denied.config.analytics.enabled, false);
  assert.ok(
    denied.rejectedPaths.some(
      (entry) => entry.path === "analytics.enabled" && entry.reason === "consent",
    ),
  );

  const allowed = resolveEffectiveConfig(local, remote, { analyticsConsent: true });
  assert.equal(allowed.config.analytics.enabled, true);
  assert.ok(allowed.appliedPaths.includes("analytics.enabled"));
});

test("remote values cannot override mandatory or locally locked fields", () => {
  const local = validInput();
  const remote = {
    schemaVersion: 1,
    environment: "production",
    rules: {
      defaultAction: "in_app",
      strictAllowlist: false,
      allowlist: ["evil.example"],
      blocklist: [],
      routingRules: [],
    },
    session: { mode: "persistent", clearOnClose: false },
    theme: { accent: "#000000", mode: "dark" },
  };

  const resolved = resolveEffectiveConfig(local, remote, {
    lockedPaths: ["theme.accent"],
  });

  assert.equal(resolved.config.rules.defaultAction, "in_app");
  assert.deepEqual(resolved.config.rules.allowlist, ["example.com", "*.news.example"]);
  assert.equal(resolved.config.environment, "development");
  assert.equal(resolved.config.session.mode, "isolated");
  assert.equal(resolved.config.session.clearOnClose, true);
  assert.equal(resolved.config.theme.accent, "#8B84FF");
  assert.equal(resolved.config.theme.mode, "dark");

  const mandatory = resolved.rejectedPaths.filter(
    (entry) => entry.reason === "mandatory",
  );
  assert.ok(mandatory.some((entry) => entry.path === "rules.defaultAction"));
  assert.ok(mandatory.some((entry) => entry.path === "session.mode"));
  assert.ok(mandatory.some((entry) => entry.path === "environment"));
  assert.ok(
    resolved.rejectedPaths.some(
      (entry) => entry.path === "theme.accent" && entry.reason === "locked",
    ),
  );
});

test("an invalid remote payload is rejected as a whole", () => {
  const local = validInput();
  const resolved = resolveEffectiveConfig(local, {
    schemaVersion: 1,
    theme: { accent: "#123456" },
    unknown: true,
  });
  assert.equal(resolved.config.theme.accent, "#8B84FF");
  assert.deepEqual(resolved.appliedPaths, []);
  assert.ok(resolved.errors.some((error) => error.startsWith("remote:")));
});

test("provenance reports local, remote, and default leaf sources", () => {
  const resolved = resolveEffectiveConfig(
    { schemaVersion: 1, theme: { accent: "#112233" } },
    { schemaVersion: 1, gadget: { tiltDegrees: 6 } },
  );
  assert.equal(resolved.provenance["theme.accent"], "local");
  assert.equal(resolved.provenance["theme.mode"], "default");
  assert.equal(resolved.provenance["gadget.tiltDegrees"], "remote");
  assert.equal(resolved.provenance["rules.defaultAction"], "default");
});

test("invalid local config still permits eligible remote appearance overrides", () => {
  const resolved = resolveEffectiveConfig(
    { schemaVersion: 99 },
    { schemaVersion: 1, theme: { accent: "#654321" } },
  );
  assert.equal(resolved.usedFallback, true);
  assert.equal(resolved.config.rules.defaultAction, "block");
  assert.equal(resolved.config.rules.strictAllowlist, true);
  assert.deepEqual(resolved.config.rules.allowlist, []);
  assert.equal(resolved.config.theme.accent, "#654321");
  assert.ok(resolved.errors.length > 0);
});

test("direct remote override application reports applied and rejected paths", () => {
  const localResult = validateConfig(validInput());
  assert.equal(localResult.ok, true);
  if (!localResult.ok) {
    return;
  }

  const result = applyEligibleRemoteOverrides(
    localResult.config,
    {
      schemaVersion: 1,
      toolbar: { share: false },
      rules: { defaultAction: "block" },
    },
    { analyticsConsent: true },
  );

  assert.equal(result.config.toolbar.share, false);
  assert.equal(result.config.rules.defaultAction, "in_app");
  assert.deepEqual(result.appliedPaths, ["toolbar.share"]);
  assert.ok(
    result.rejectedPaths.some(
      (entry) => entry.path === "rules.defaultAction" && entry.reason === "mandatory",
    ),
  );
  assert.deepEqual(result.errors, []);
});

test("published config.schema.json matches the runtime schema", () => {
  const file = new URL("../config.schema.json", import.meta.url);
  const published: unknown = JSON.parse(readFileSync(file, "utf8"));
  assert.deepEqual(published, configSchema);
});

function validInput(): Record<string, unknown> {
  return {
    schemaVersion: 1,
    environment: "development",
    rules: {
      defaultAction: "in_app",
      strictAllowlist: true,
      allowlist: ["example.com", "*.news.example"],
      blocklist: ["malware.example", "*.tracking.example"],
      routingRules: [
        {
          id: "news",
          host: "news.example",
          includeSubdomains: true,
          pathPrefix: "/article",
          action: "in_app",
        },
      ],
    },
    theme: {
      mode: "auto",
      preset: "webby",
      accent: "#8B84FF",
      cornerRadius: 24,
      glassIntensity: 0.72,
    },
    toolbar: {
      back: true,
      forward: true,
      reload: true,
      share: true,
      openExternally: true,
      close: true,
    },
    gadget: {
      preferredCorner: "bottom-right",
      visiblePortion: 0.1,
      draggable: true,
      tiltDegrees: 4,
    },
    timer: {
      mode: "active_visible",
      requiredSeconds: 10,
      pauseWhenMinimized: true,
      pauseWhenLoading: true,
    },
    session: {
      mode: "isolated",
      clearOnClose: true,
      retentionDays: 0,
    },
    analytics: {
      enabled: false,
      events: ["page_loaded"],
    },
    errors: {
      mode: "inline",
      showErrorCode: false,
      blockedTitle: "Link blocked",
      blockedMessage: "This link cannot be opened in Webby.",
      offlineMessage: "You appear to be offline.",
      genericMessage: "This page could not be loaded.",
    },
  };
}
