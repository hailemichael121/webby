# API Documentation

**Status:** Phase 1A TypeScript reference contract is in [contract.md](contract.md). Kotlin URL-policy parity passes 62/62 fixtures, and a Kotlin interface contract exists in `webby-runtime`, but no native `Webby` implementation or Android WebView controller is complete. The source of truth is `packages/public-types` plus the reference engine and fixtures.

Contents:

- Public API reference maintained from `packages/public-types` and the Phase 1A contract.
- Strongly typed events and result models.
- Stable error-code reference.
- Adapter behavioral contract.
- Five-line integration examples per platform.
- Lifecycle and host-state restoration guidance.
- Explicit unsupported-feature behavior.

## Resolved handoff contract

When `Webby.open()` routes a URL to `external` or `system_auth`, the call resolves as a handoff result, not as a browsing session:

```typescript
interface WebbyResult {
  sessionId: string;
  url: string;
  secondsSpent: 0;
  secondsRequired: 0;
  completed: false;
  leftEarly: boolean;
  reason: "handed_off_external" | "handed_off_auth";
}
```

Rules:

- No timer starts for a handoff. Timing fields are zero and cannot imply viewing.
- `reason` is `handed_off_external` for an approved external system handler.
- `reason` is `handed_off_auth` for an official system authentication session.
- For official authentication sessions, Webby emits `onAuthReturn(callbackUrl)` when the system flow returns a callback URL.
- The host app validates the callback state and performs the token exchange.
- Webby never receives, stores, logs, or forwards tokens or credentials.
- External handoffs do not emit an auth-return callback.
- The final `leftEarly` value and session correlation behavior must be frozen in Phase 1A without weakening these rules.

## Naming

- Public object: `Webby`.
- Public types use the `Webby` prefix: `WebbyResult`, `WebbyOpenOptions`, `WebbyRouteAction`, `WebbyBrowserState`.
- Android package: `com.webby.sdk`.
- npm scope: `@webby`.
- Swift module: `Webby`.

TODO(webby): generate documentation from types and fixtures after the native policy parity is recorded; Kotlin parity passes 62/62, Swift parity and Phase 2 signing remain pending.
