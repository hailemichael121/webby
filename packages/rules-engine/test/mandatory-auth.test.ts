import assert from "node:assert/strict";
import test from "node:test";

import {
  MANDATORY_AUTH_POLICY,
  MANDATORY_AUTH_POLICY_VERSION,
  matchMandatoryAuth,
} from "../src/index.ts";

test("mandatory authentication policy is versioned and explicit", () => {
  assert.match(MANDATORY_AUTH_POLICY_VERSION, /^\d+\.\d+\.\d+$/u);
  assert.ok(MANDATORY_AUTH_POLICY.length > 20);
  const ids = new Set(MANDATORY_AUTH_POLICY.map((entry) => entry.id));
  assert.equal(ids.size, MANDATORY_AUTH_POLICY.length);
  assert.ok(MANDATORY_AUTH_POLICY.every((entry) => entry.pathPrefix.startsWith("/")));
  assert.ok(Object.isFrozen(MANDATORY_AUTH_POLICY));
  assert.ok(MANDATORY_AUTH_POLICY.every((entry) => Object.isFrozen(entry)));
});

test("Google account endpoints are detected across paths and regions", () => {
  const cases: ReadonlyArray<readonly [string, string]> = [
    ["accounts.google.com", "/o/oauth2/v2/auth"],
    ["accounts.google.com", "/o/saml2/idp/SSOService.php"],
    ["accounts.google.com", "/ServiceLogin"],
    ["accounts.google.com", "/signin/v2/identifier"],
    ["accounts.google.com", "/v3/signin/identifier"],
    ["accounts.google.com", "/gsi/select"],
    ["accounts.google.co.uk", "/o/oauth2/v2/auth"],
    ["accounts.youtube.com", "/accounts/SetSID"],
  ];

  for (const [host, path] of cases) {
    const match = matchMandatoryAuth(host, path);
    assert.notEqual(match, null, `expected mandatory auth for ${host}${path}`);
    assert.equal(match?.provider, "google");
  }
});

test("Apple ID endpoints are detected", () => {
  for (const [host, path] of [
    ["appleid.apple.com", "/auth/authorize"],
    ["appleid.apple.com", "/sign-in"],
    ["idmsa.apple.com", "/appleauth/auth"],
  ] as const) {
    const match = matchMandatoryAuth(host, path);
    assert.notEqual(match, null, `expected mandatory auth for ${host}${path}`);
    assert.equal(match?.provider, "apple");
  }
});

test("Facebook OAuth and login endpoints are detected", () => {
  for (const [host, path] of [
    ["www.facebook.com", "/dialog/oauth"],
    ["www.facebook.com", "/v19.0/dialog/oauth"],
    ["m.facebook.com", "/login.php"],
    ["www.facebook.com", "/login/device-based/regular/login"],
    ["web.facebook.com", "/checkpoint/block"],
    ["graph.facebook.com", "/oauth/authorize"],
  ] as const) {
    const match = matchMandatoryAuth(host, path);
    assert.notEqual(match, null, `expected mandatory auth for ${host}${path}`);
    assert.equal(match?.provider, "facebook");
  }
});

test("host lookalikes and non-auth paths do not match mandatory policy", () => {
  for (const [host, path] of [
    ["accounts.google.com.attacker.invalid", "/o/oauth2/v2/auth"],
    ["evil-accounts.google.com", "/o/oauth2/v2/auth"],
    ["accounts.google.com", "/login"],
    ["appleid.apple.com.attacker.invalid", "/auth/authorize"],
    ["www.facebook.com.attacker.invalid", "/dialog/oauth"],
    ["notfacebook.com", "/dialog/oauth"],
  ] as const) {
    assert.equal(
      matchMandatoryAuth(host, path),
      null,
      `must not match mandatory auth for ${host}${path}`,
    );
  }
});

test("auth matching decodes percent escapes, ignores case, and strips a trailing dot", () => {
  const encoded = matchMandatoryAuth("accounts.google.com", "/sign%69n/v2");
  assert.notEqual(encoded, null);
  assert.equal(encoded?.provider, "google");

  const uppercase = matchMandatoryAuth("ACCOUNTS.GOOGLE.COM.", "/SIGNIN/V2");
  assert.notEqual(uppercase, null);
  assert.equal(uppercase?.provider, "google");

  const prefixBoundary = matchMandatoryAuth("accounts.google.com", "/signinbox");
  assert.equal(prefixBoundary, null);
});
