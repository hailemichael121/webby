# Webby Phase 1A Contract

**Status:** TypeScript reference implemented and tested. Native parity is **UNVERIFIED**. Phase 2 signing, remote transport, and verification are not implemented and are not claimed here.

This document is maintained manually from `packages/public-types`, `packages/rules-engine`, `packages/config-schema`, and the shared fixture table. The code and fixtures are authoritative.

## Public SDK surface

```typescript
interface Webby {
  init(options: { appKey: string; environment?: "development" | "production" }): Promise<void>;
  open(url: string, options?: WebbyOpenOptions): Promise<WebbyResult>;
  close(): Promise<void>;
  minimize(): Promise<void>;
  expand(): Promise<void>;
  setGadgetPosition(corner: "top-right" | "bottom-right"): Promise<void>;
  isOpen(): Promise<boolean>;
  on<E extends WebbyEventName>(event: E, listener: WebbyEventListener<E>): WebbyUnsubscribe;
  onAuthReturn(listener: (payload: WebbyAuthReturnEvent) => void): WebbyUnsubscribe;
}
```

`WebbyOpenOptions` may override the timer (`requiredSeconds`, `pauseWhenMinimized`), theme (`mode`, `accent`), and a host-defined `source` label. `source` is attribution data, never a security input.

`WebbyResult` contains:

```typescript
{
  sessionId: string;
  url: string;
  secondsSpent: number;
  secondsRequired: number;
  completed: boolean;
  leftEarly: boolean;
  reason:
    | "completed"
    | "closed_by_user"
    | "closed_by_app"
    | "error"
    | "blocked"
    | "handed_off_external"
    | "handed_off_auth";
}
```

### Handoff results

An `external` or `system_auth` policy decision resolves `open()` through `createHandoffResult()`:

- `completed: false`
- `leftEarly: false`
- `secondsSpent: 0`
- `secondsRequired: 0`
- `reason: "handed_off_external"` or `"handed_off_auth"`

No timer starts for a handoff, and the result cannot imply viewing. For official authentication sessions, the host receives `auth_return` / `onAuthReturn` with the callback URL. The host validates callback state and performs token exchange; Webby never receives, stores, logs, or forwards tokens or credentials.

## Events

| Event | Payload highlights |
|---|---|
| `opened` | `sessionId`, `url`, `timestamp` |
| `navigated` | `sessionId`, `url`, `isMainFrame`, `timestamp` |
| `tick` | `sessionId`, `secondsSpent`, `secondsRequired`, `paused`, `timestamp` |
| `completed` | `sessionId`, `result`, `timestamp` |
| `closed` | `sessionId`, `result`, `timestamp` |
| `blocked` | `sessionId`, `url`, `isMainFrame`, `reason`, `errorCode`, `timestamp` |
| `error` | `sessionId` or null, stable `code`, safe `message`, `timestamp` |
| `auth_return` | `sessionId`, `callbackUrl`, `timestamp` |

Event payloads are fully typed; public payloads do not use `unknown`. Main-frame and subframe navigation are distinguished explicitly. `auth_return` is emitted only for official authentication sessions.

## Error codes

`INVALID_URL`, `BLOCKED_BY_POLICY`, `REQUIRES_SYSTEM_AUTH`, `UNSUPPORTED_SCHEME`, `NAVIGATION_FAILED`, `SSL_ERROR`, `NETWORK_OFFLINE`, `NAVIGATION_TIMEOUT`, `CONFIG_INVALID`, `CONFIG_SIGNATURE_INVALID`, `UNSUPPORTED_PLATFORM_FEATURE`, `SESSION_CLOSED`, `VERIFICATION_FAILED`.

`WebbyError` carries a stable code and a sanitized safe message. Hosts must branch on `code`, not message text.

## URL policy pipeline

1. Parse and normalize the URL. Malformed input blocks.
2. Enforce mandatory authentication policy. Restricted Google, Apple, and Facebook host/path-prefix endpoints select `system_auth`.
3. Apply the application blocklist.
4. Apply strict allowlist refusal.
5. Evaluate explicit routing rules.
6. Apply the configured default action.

`block` is most restrictive and `in_app` is least restrictive. When multiple routing rules match:

```text
block (5) > ask (4) > system_auth (3) > external (2) > in_app (1)
```

Ties prefer a longer path prefix, then an exact host over a subdomain match, then the earlier rule. The mandatory authentication policy is checked before application configuration and cannot be removed, reordered, or weakened by local or remote config.

### Normalization

- Input is trimmed; empty, whitespace/control text, missing schemes, and malformed percent escapes fail with `INVALID_URL`.
- HTTPS is the only in-app scheme. Scheme and host are canonicalized with WHATWG URL; hosts are lowercase, IDNs use punycode, trailing dots are stripped, and default port 443 is removed.
- Userinfo, missing hosts, cleartext HTTP, and nonstandard HTTPS ports are rejected.
- `mailto:`, `tel:`, and `sms:` are validated hostless external handoffs and never load in-app.
- `intent:`, `file:`, `javascript:`, `data:`, `blob:`, `about:`, and unknown schemes block by default.

### Decisions and redirects

`PolicyDecision` contains `action`, `normalizedUrl` (null when blocked), stable `reason`, `matchedRule` (`id` and `kind`), and an optional stable `errorCode`.

`evaluateRedirectChain(startUrl, redirectTargets, config?)` evaluates the start URL and every redirect target, stops at the first non-`in_app` decision, and returns all evaluated `hops` plus `finalDecision`. A redirect cannot bypass a block, strict allowlist, mandatory auth, or handoff decision.

## Configuration

`config.schema.json` is JSON Schema draft 2020-12 for `schemaVersion: 1` and covers `rules`, `theme`, `toolbar`, `gadget`, `timer`, `session`, `analytics`, and `errors`. Every object sets `additionalProperties: false`; unknown keys, malformed host patterns, invalid enums, and out-of-range values are rejected.

- `validateConfig()` returns either a fully materialized config or safe errors, without throwing or echoing input values.
- `parseConfigOrFallback()` uses `SAFE_DEFAULT_CONFIG` for missing or invalid input. The fallback uses strict allowlisting with an empty allowlist and default action `block`, while keeping usable appearance defaults.
- `resolveEffectiveConfig()` / `applyEligibleRemoteOverrides()` reject remote changes to mandatory fields, developer-locked paths, and analytics enablement without consent. Provenance is reported per effective leaf as `local`, `remote`, or `default`.

No signature verification is implemented in Phase 1A. Remote configuration transport, publishing, rollback, and signature validation remain Phase 2 work.

## Shared fixtures

`packages/test-fixtures/fixtures.json` is the cross-platform source of truth. The TypeScript engine runs every fixture and reports fixture ID plus expected versus actual results. Coverage includes spoofing, userinfo, IDN, normalization edges, paths/wildcards, redirects, special schemes, provider authentication, strict allowlists, blocklists, defaults, and conflicts.

No Kotlin or Swift engine currently runs this table. Native fixture parity and the Phase 1A gate remain **UNVERIFIED** until recorded native results exist.

## Verification commands

```bash
pnpm install
pnpm test
pnpm run typecheck
pnpm run test:rules
pnpm run test:config
pnpm run test:types
```

The rules suite includes a deterministic 5000-case seeded fuzz run. Override the seed with `WEBBY_FUZZ_SEED`; assertion messages include the seed.

## Known limitations

- No SDK runtime, WebView, native engine, or adapter is implemented in these packages.
- Native Android/iOS behavior and fixture parity are unverified.
- No configuration signing, network fetch, dashboard, or rollback.
- No popup UI, timing runtime, storage isolation, or analytics pipeline.
- Client-side timing remains a measurement result, never proof of attention.
