import assert from "node:assert/strict";
import test from "node:test";

import {
  createHandoffResult,
  isWebbyError,
  WEBBY_ERROR_CODES,
  WEBBY_EVENT_NAMES,
  WebbyError,
} from "../src/index.ts";
import type {
  Webby,
  WebbyEventMap,
  WebbyHandoffResult,
  WebbyNavigatedEvent,
  WebbyOpenedEvent,
  WebbyResult,
} from "../src/index.ts";

declare const webby: Webby;

function typeOnlyChecks(): void {
  const external = createHandoffResult({
    sessionId: "session-1",
    url: "https://example.com/",
    reason: "handed_off_external",
  });
  const auth = createHandoffResult({
    sessionId: "session-2",
    url: "https://accounts.google.com/o/oauth2/v2/auth",
    reason: "handed_off_auth",
  });

  const zeroSpent: 0 = external.secondsSpent;
  const zeroRequired: 0 = auth.secondsRequired;
  const notCompleted: false = external.completed;
  const notLeftEarly: false = auth.leftEarly;
  const handoff: WebbyHandoffResult = external;
  const result: WebbyResult = handoff;
  void [zeroSpent, zeroRequired, notCompleted, notLeftEarly, result];

  const eventMap: WebbyEventMap = {
    opened: {
      sessionId: "session-1",
      url: "https://example.com/",
      timestamp: "2026-10-21T00:00:00.000Z",
    },
    navigated: {
      sessionId: "session-1",
      url: "https://example.com/next",
      isMainFrame: true,
      timestamp: "2026-10-21T00:00:01.000Z",
    },
    tick: {
      sessionId: "session-1",
      secondsSpent: 1,
      secondsRequired: 10,
      paused: false,
      timestamp: "2026-10-21T00:00:02.000Z",
    },
    completed: {
      sessionId: "session-1",
      result: {
        sessionId: "session-1",
        url: "https://example.com/",
        secondsSpent: 10,
        secondsRequired: 10,
        completed: true,
        leftEarly: false,
        reason: "completed",
      },
      timestamp: "2026-10-21T00:00:10.000Z",
    },
    closed: {
      sessionId: "session-1",
      result: {
        sessionId: "session-1",
        url: "https://example.com/",
        secondsSpent: 10,
        secondsRequired: 10,
        completed: true,
        leftEarly: false,
        reason: "completed",
      },
      timestamp: "2026-10-21T00:00:11.000Z",
    },
    blocked: {
      sessionId: "session-1",
      url: "https://example.com/blocked",
      isMainFrame: true,
      reason: "blocklist",
      errorCode: "BLOCKED_BY_POLICY",
      timestamp: "2026-10-21T00:00:12.000Z",
    },
    error: {
      sessionId: null,
      code: "CONFIG_INVALID",
      message: "The Webby configuration is invalid.",
      timestamp: "2026-10-21T00:00:13.000Z",
    },
    auth_return: {
      sessionId: "session-2",
      callbackUrl: "myapp://auth/callback?state=opaque",
      timestamp: "2026-10-21T00:00:14.000Z",
    },
  };
  void eventMap;

  // @ts-expect-error - a completed reason is not a handoff reason.
  createHandoffResult({ sessionId: "s", url: "https://example.com/", reason: "completed" });

  // @ts-expect-error - unknown events are rejected at compile time.
  webby.on("bogus", () => undefined);

  // @ts-expect-error - listener payload must match the selected event.
  webby.on("opened", (payload: WebbyNavigatedEvent) => void payload);

  const opened: WebbyOpenedEvent = {
    sessionId: "session-1",
    url: "https://example.com/",
    timestamp: "2026-10-21T00:00:00.000Z",
  };
  void opened;
}

void typeOnlyChecks;

test("handoff helper always returns zero timing and false completion", () => {
  const external = createHandoffResult({
    sessionId: "session-external",
    url: "https://example.com/",
    reason: "handed_off_external",
  });
  assert.deepEqual(external, {
    sessionId: "session-external",
    url: "https://example.com/",
    secondsSpent: 0,
    secondsRequired: 0,
    completed: false,
    leftEarly: false,
    reason: "handed_off_external",
  });

  const auth = createHandoffResult({
    sessionId: "session-auth",
    url: "https://appleid.apple.com/auth/authorize",
    reason: "handed_off_auth",
  });
  assert.equal(auth.secondsSpent, 0);
  assert.equal(auth.secondsRequired, 0);
  assert.equal(auth.completed, false);
  assert.equal(auth.leftEarly, false);
  assert.equal(auth.reason, "handed_off_auth");
});

test("event names and error codes are stable runtime tables", () => {
  assert.deepEqual(Object.keys(WEBBY_EVENT_NAMES).sort(), [
    "auth_return",
    "blocked",
    "closed",
    "completed",
    "error",
    "navigated",
    "opened",
    "tick",
  ]);
  assert.equal(WEBBY_EVENT_NAMES.auth_return, "auth_return");
  assert.equal(WEBBY_ERROR_CODES.length, 13);
  assert.ok(WEBBY_ERROR_CODES.includes("REQUIRES_SYSTEM_AUTH"));
});

test("WebbyError exposes a stable code and sanitizes safe messages", () => {
  const error = new WebbyError("INVALID_URL");
  assert.equal(error.code, "INVALID_URL");
  assert.equal(error.message, "The link is not a valid URL.");
  assert.equal(error.name, "WebbyError");
  assert.ok(isWebbyError(error));
  assert.equal(JSON.stringify(error.toJSON()), JSON.stringify({
    code: "INVALID_URL",
    message: "The link is not a valid URL.",
  }));

  const custom = new WebbyError(
    "NAVIGATION_FAILED",
    "\u0000line one\nline two   ".repeat(40),
  );
  assert.doesNotMatch(custom.message, /[\u0000\n]/u);
  assert.ok(custom.message.length <= 200);
  assert.equal(isWebbyError({ code: "INVALID_URL", message: "structural" }), true);
  assert.equal(isWebbyError({ code: "NOT_A_CODE", message: "structural" }), false);
});
