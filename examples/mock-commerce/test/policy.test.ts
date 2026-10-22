import assert from "node:assert/strict";
import test from "node:test";

import { resolveStoreLink } from "../src/policy.ts";

test("checkout stays in the Webby demo surface", () => {
  const route = resolveStoreLink("https://example.com/checkout");
  assert.equal(route.kind, "in_app");
  assert.equal(route.url, "https://example.com/checkout");
  assert.equal(route.reason, "routing_rule");
});

test("allowed product pages stay in-app", () => {
  const route = resolveStoreLink("https://example.com/products/field-notes");
  assert.equal(route.kind, "in_app");
  assert.equal(route.reason, "default_action");
});

test("Google sign-in is a mandatory system auth handoff", () => {
  const route = resolveStoreLink(
    "https://accounts.google.com/o/oauth2/v2/auth?client_id=demo",
  );
  assert.equal(route.kind, "system_auth");
  assert.equal(route.reason, "mandatory_auth");
});

test("mailto is an external handoff and never in-app", () => {
  const route = resolveStoreLink("mailto:hello@example.com");
  assert.equal(route.kind, "external");
  assert.equal(route.reason, "special_scheme_handoff");
  assert.equal(route.url, "mailto:hello@example.com");
});

test("unknown hosts fail closed under the strict allowlist", () => {
  const route = resolveStoreLink("https://track.unknown.test/order/ff-1042");
  assert.equal(route.kind, "blocked");
  assert.equal(route.url, null);
  assert.ok(route.reason === "blocklist" || route.reason === "strict_allowlist");
});

test("lookalike hosts never borrow the allowlist", () => {
  const route = resolveStoreLink("https://example.com.attacker.invalid/checkout");
  assert.equal(route.kind, "blocked");
  assert.equal(route.reason, "strict_allowlist");
});

test("cleartext HTTP fails closed", () => {
  const route = resolveStoreLink("http://example.com/checkout");
  assert.equal(route.kind, "blocked");
  assert.equal(route.reason, "cleartext_http");
});
