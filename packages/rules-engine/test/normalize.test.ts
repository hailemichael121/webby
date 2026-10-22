import assert from "node:assert/strict";
import test from "node:test";

import { normalizeUrl } from "../src/index.ts";

test("HTTPS canonicalization lowercases scheme/host and strips trailing dots", () => {
  const result = normalizeUrl("HTTPS://EXAMPLE.COM./Path?x=1#frag");
  assert.equal(result.ok, true);
  if (!result.ok) {
    return;
  }
  assert.equal(result.value.kind, "https");
  assert.equal(result.value.url, "https://example.com/Path?x=1#frag");
  assert.equal(result.value.host, "example.com");
  assert.equal(result.value.path, "/Path");
});

test("HTTPS default port 443 is canonicalized away", () => {
  const result = normalizeUrl("https://example.com:443/");
  assert.equal(result.ok, true);
  if (!result.ok) {
    return;
  }
  assert.equal(result.value.kind, "https");
  assert.equal(result.value.url, "https://example.com/");
});

test("IDN hosts are normalized through WHATWG URL", () => {
  const result = normalizeUrl("https://münchen.example/straße");
  assert.equal(result.ok, true);
  if (!result.ok) {
    return;
  }
  assert.equal(result.value.kind, "https");
  assert.equal(result.value.host, "xn--mnchen-3ya.example");
  assert.equal(result.value.url, "https://xn--mnchen-3ya.example/stra%C3%9Fe");
});

test("userinfo is rejected for HTTPS and HTTP", () => {
  for (const url of [
    "https://user@example.com/",
    "https://user:pass@example.com/",
    "https://@example.com/",
    "https://example.com:443@attacker.invalid/",
    "http://user@example.com/",
  ]) {
    const result = normalizeUrl(url);
    assert.equal(result.ok, false, `userinfo URL must fail: ${url}`);
    if (!result.ok) {
      assert.equal(result.errorCode, "INVALID_URL");
      assert.equal(result.reason, "invalid_url");
    }
  }
});

test("cleartext HTTP and nonstandard HTTPS ports are blocked", () => {
  const http = normalizeUrl("http://example.com/");
  assert.equal(http.ok, false);
  if (!http.ok) {
    assert.equal(http.errorCode, "BLOCKED_BY_POLICY");
    assert.equal(http.reason, "cleartext_http");
  }

  for (const url of [
    "https://example.com:8443/",
    "https://example.com:80/",
    "https://example.com:0/",
  ]) {
    const result = normalizeUrl(url);
    assert.equal(result.ok, false, `nonstandard port must fail: ${url}`);
    if (!result.ok) {
      assert.equal(result.errorCode, "BLOCKED_BY_POLICY");
      assert.equal(result.reason, "nonstandard_port");
    }
  }
});

test("unsupported schemes are blocked by default", () => {
  for (const url of [
    "intent://scan/#Intent;scheme=zxing;end",
    "file:///etc/passwd",
    "javascript:alert(1)",
    "data:text/html,hello",
    "blob:https://example.com/id",
    "about:blank",
    "myapp://open",
    "ftp://example.com/file",
  ]) {
    const result = normalizeUrl(url);
    assert.equal(result.ok, false, `unsupported scheme must fail: ${url}`);
    if (!result.ok) {
      assert.equal(result.errorCode, "UNSUPPORTED_SCHEME");
      assert.equal(result.reason, "unsupported_scheme");
    }
  }
});

test("malformed URLs fail before policy matching", () => {
  for (const url of [
    "",
    "   ",
    "example.com/path",
    "https:///path",
    "https:example.com",
    "https://example.com/%zz",
    "https://example.com/%2",
    "https://example.com/%E0%A4%A",
    "https:\\\\example.com\\path",
    "https://exa mple.com/",
    "https://example.com/\npath",
  ]) {
    const result = normalizeUrl(url);
    assert.equal(result.ok, false, `malformed URL must fail: ${JSON.stringify(url)}`);
    if (!result.ok) {
      assert.equal(result.errorCode, "INVALID_URL");
      assert.equal(result.reason, "invalid_url");
    }
  }
});

test("mailto, tel, and sms are validated hostless external handoffs", () => {
  const cases = [
    ["mailto:user@example.com?subject=Hello%20Webby", "mailto"],
    ["tel:+15551234567", "tel"],
    ["sms:+15551234567?body=Hello", "sms"],
  ] as const;

  for (const [url, scheme] of cases) {
    const result = normalizeUrl(url);
    assert.equal(result.ok, true, `special scheme must parse: ${url}`);
    if (!result.ok) {
      continue;
    }
    assert.equal(result.value.kind, "external");
    if (result.value.kind === "external") {
      assert.equal(result.value.scheme, scheme);
      assert.equal(result.value.url, url);
    }
  }

  for (const url of ["mailto:", "tel:", "sms:", "mailto://user@example.com"]) {
    const result = normalizeUrl(url);
    assert.equal(result.ok, false, `invalid special scheme must fail: ${url}`);
    if (!result.ok) {
      assert.equal(result.errorCode, "INVALID_URL");
    }
  }
});
