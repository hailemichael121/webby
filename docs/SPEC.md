# Webby — Product and System Specification

**Version:** 1.0 (proposed)
**Status:** Android Phase 0 prototype implemented; permanent test harness in progress
**Working name:** Webby
**Product category:** Developer infrastructure / embedded browser SDK

---

## 1. Product summary

Webby is a cross-platform SDK that lets mobile applications open web links inside their own app through a customizable floating browser.

The page occupies the main screen. The host app becomes a compact, draggable, slightly tilted gadget parked mostly off-screen at a corner. The user can browse, move the gadget, minimize the browser, expand it again, and close back into the host app.

Webby's value is not the browser engine. It is the reusable interaction layer, cross-platform contract, URL policy, lifecycle management, timing, configuration, and developer tooling around that engine.

**Product principle:** Any supported link. Inside your app. On your terms.

Webby targets, in order:

1. Native Android (Kotlin).
2. Native iOS (Swift).
3. Thin wrappers for React Native, Flutter, and Capacitor.

## 2. Goals

- Make opening an in-app link a reliable, branded, controlled experience.
- Give developers deterministic URL routing and mandatory security restrictions.
- Provide a distinctive floating browser and host-app gadget interaction.
- Define one behavioral contract across native and cross-platform integrations.
- Work offline from a cached, verified configuration.
- Measure browser-visible time honestly, without claiming proof of attention.
- Offer opt-in, privacy-aware analytics and optional server-side evidence validation.
- Let developers change eligible behavior remotely without weakening mandatory policy.

## 3. Non-goals

These are architectural constraints, not optional settings:

- Webby is not a workaround for websites that prohibit embedded browsing.
- Webby is not a mechanism for bypassing OAuth restrictions or forcing third-party sign-in into WebViews.
- Webby is not a general-purpose browser with tabs, bookmarks, password storage, or browser history.
- Webby is not an advertising network or an ad injection system.
- Webby does not bypass paywalls, content blockers, website terms, or platform restrictions.
- Webby does not guarantee that a client-side timer proves a person watched or read content.
- Webby does not close unrelated applications or draw system-wide overlays. The normal experience requires no overlay permission.
- Webby does not replace native payment, identity, or authentication flows.
- Webby does not collect page content, cookies, form inputs, passwords, or full URL paths/query strings by default.

## 4. Users and primary use cases

**Mobile developers** integrate the SDK and define link policy.
**Product and growth teams** configure appearance, timing, analytics, and verification.
**End users** browse a link without leaving the host app and can return to their prior context.

Primary use cases:

- Open an article, offer, documentation page, or partner page inside the host app.
- Block disallowed or unsafe destinations.
- Send restricted sign-in flows to the system browser or official authentication session.
- Measure time on an allowed link for engagement reporting.
- Reward a completed session only after trusted backend validation.
- Rebrand the browser chrome to match the host application.

## 5. Functional requirements

| ID | Requirement |
|---|---|
| FR-01 | Applications can initialize Webby with a public application key and local configuration. |
| FR-02 | Applications can open a URL explicitly or route a user-tapped link through Webby. |
| FR-03 | Each application can configure allowed domains, blocked domains, path patterns, routing rules, and a default action. |
| FR-04 | The SDK enforces a built-in authentication and unsafe-scheme policy that applications cannot weaken. |
| FR-05 | The browser supports expanded and compact modes, draggable positioning, corner snapping, minimization, and closure. |
| FR-06 | The SDK emits lifecycle events and results that let the host app restore its previous state. |
| FR-07 | Developers can configure toolbar visibility, colors, corner radii, glass intensity, typography, progress indicators, and animations within supported limits. |
| FR-08 | Developers can select supported cookie and storage policies without gaining access to unrelated host-app data. |
| FR-09 | The SDK measures qualifying browser-visible time according to the configured timing policy. |
| FR-10 | Applications can opt into approved lifecycle and navigation analytics. |
| FR-11 | The dashboard can publish versioned, signed configurations that SDKs verify. |
| FR-12 | The browser operates from its last verified configuration and shows local error pages when offline. |
| FR-13 | Android, iOS, React Native, Flutter, and Capacitor expose the same core operations and behavior. |
| FR-14 | The browser supports screen readers, adequate contrast, dynamic text where practical, accessible gestures, and reduced motion. |

## 6. Non-functional requirements

Initial targets to validate during implementation:

| Requirement | Target |
|---|---|
| Cached-configuration startup | No network dependency |
| Browser open latency | Under 300 ms for a warm, ready instance, excluding navigation |
| Remote configuration | Asynchronous; never blocks browser initialization |
| Configuration integrity | Cryptographically verified |
| Network transport | HTTPS |
| Analytics | Opt-in and consent-aware |
| Native stability | Never block the host application's main UI thread |
| Data retention | Configurable policy with documented defaults |
| Platform support | Explicitly tested OS and framework versions |
| Accessibility | Keyboard, screen-reader, reduced-motion, and contrast support where applicable |

Performance figures are engineering targets, not guarantees.

## 7. System architecture

Webby has three products.

### 7.1 Webby SDK

Installed in the developer's application. It includes:

- Native browser core (Android WebView / iOS WKWebView).
- Floating-window controller.
- URL rules engine.
- Session manager.
- Timer engine.
- Theme and toolbar renderer.
- Event dispatcher.
- Configuration client.
- Optional analytics client.

The SDK remains functional without a Webby account or internet connection after initialization and local configuration.

### 7.2 Webby Cloud

Control plane for:

- Application registration.
- Remote configuration, versioning, signing, and rollback.
- Public application-key management.
- Analytics ingestion and aggregation.
- Team permissions.
- Optional verification services.

The SDK must not require a cloud round trip every time a link opens.

### 7.3 Webby Dashboard

Developer-facing control center for rules, appearance, toolbar, gadget, timing, sessions, privacy, analytics, errors, and publishing. It includes a URL routing simulator and must show the effective value and source of each setting.

### 7.4 Native core

- Native code owns browser behavior, navigation policy, security decisions, gestures, storage, and timer state.
- Android should use Kotlin, Android WebView, lifecycle APIs, the native view hierarchy, Jetpack where appropriate, and platform cryptography.
- iOS should use Swift, WKWebView, UIViewController containment, UIKit animation and gestures, and CryptoKit.
- The browser is presented inside the host app's supported UI hierarchy. Do not require system overlay permissions for the normal experience.
- A separate iOS UIWindow is not a universal solution for resizing the host app. The compact representation must be a snapshot, a dedicated miniature interface, or another host-provided compact view.
- Webby must never assume an arbitrary host app's entire live UI can be resized or moved without host cooperation.

### 7.5 Framework adapters

Adapters remain thin and implement a shared behavioral contract:

| Adapter | Responsibility |
|---|---|
| React Native | TypeScript API, native module, event forwarding |
| Flutter | Dart API, platform channels, native view/controller integration |
| Capacitor | TypeScript plugin, native plugin bridge |
| Native Android | Kotlin public API |
| Native iOS | Swift public API |

Browser logic, security policy, and native gesture logic must not be reimplemented in each wrapper.

### 7.6 Browser state machine

The implementation uses an explicit state machine, not animation state:

`Idle → Evaluating → (Blocked | External | Opening) → Loading → Expanded ⇄ Compact; Expanded ⇄ Dragging; Loading → Error → Loading/Closing; Expanded/Compact → Closing → Idle`

Additional requirements:

- The timer listens to state transitions only.
- Animation completion is never evidence of elapsed time or task completion.
- Close is idempotent.
- Each session has a deterministic lifecycle and stable identifier.

### 7.7 Host application state preservation

Webby does not serialize an arbitrary host UI. The host app:

1. Records its own route, selection, scroll position, cart, or other relevant state before opening a link.
2. Calls Webby.
3. Receives lifecycle events and the final result.
4. Restores its own state after the browser closes.

The compact gadget is a snapshot or host-provided compact view, not a live resized copy of the whole app.

## 8. Link rules engine

Every URL passes through one deterministic pipeline:

1. Parse and normalize the URL.
2. Reject malformed URLs and unsupported schemes.
3. Enforce mandatory authentication and security policies.
4. Apply the application's blocklist.
5. Apply strict allowlist mode if enabled.
6. Evaluate explicit routing rules.
7. Apply the configured default action.
8. Record an approved policy decision event only when analytics are enabled.

The most restrictive applicable decision wins. The fixture suite defines deterministic conflict resolution. `block` is the strictest user-visible outcome; `in_app` is the least restrictive.

### 8.1 Actions

| Action | Behavior |
|---|---|
| `in_app` | Open inside Webby |
| `external` | Open through an approved system handler |
| `system_auth` | Use an approved system authentication flow |
| `ask` | Present a choice to the user |
| `block` | Refuse navigation and show the configured message |

### 8.2 Matching

Support:

- Exact host matches.
- Subdomain matching.
- Explicit wildcard domains.
- Path prefixes.
- Carefully constrained path patterns.
- Optional advanced regular expressions, disabled by default where practical.

Matching uses parsed URL components, never raw string suffixes. `example.com.attacker.invalid` must never match `example.com`. Handle uppercase hosts, userinfo, punycode/IDN, trailing dots, ports, percent-encoding, and redirects through canonicalization and tests.

### 8.3 Schemes

WebView navigation defaults to HTTPS. Cleartext HTTP is blocked unless a documented exception exists.

Special schemes such as `tel:`, `mailto:`, `sms:`, custom app links, and Android intent URLs:

1. Are parsed and validated.
2. Are matched against policy.
3. Are handed to the operating system only when permitted.
4. Never load into the WebView.
5. Return a clear result when no approved handler exists.

### 8.4 Mandatory authentication policy

Webby ships with a non-removable, versionable authentication policy module, not scattered hostname strings. It covers restricted providers such as Google, Apple, and applicable Facebook sign-in flows, including multiple domains, redirects, and changing endpoints.

Webby must not:

- Spoof user agents.
- Conceal embedded-browser identity.
- Inject authentication workarounds.
- Override a provider's decision to reject an embedded browser.

When a restricted flow is detected, Webby routes it to the supported system browser or official platform authentication session. An application may add restrictions but cannot remove mandatory ones. Redirect targets and popups are re-evaluated before navigation.

## 9. Configuration

Configuration exists locally and remotely. Local configuration is the offline baseline and must be present in production builds. Remote configuration can override only eligible fields.

### 9.1 Precedence

1. Mandatory SDK security policy.
2. Local fields locked by the developer.
3. Last verified remote configuration.
4. Unlocked local configuration.
5. Safe SDK defaults.

A remote configuration must never override mandatory restrictions, local locks, or consent requirements.

### 9.2 Schema sections

`schemaVersion` 1 defines:

- `rules`: default action, strict allowlist, allowlist, blocklist, routing rules.
- `theme`: mode, preset, accent, corner radius, glass intensity.
- `toolbar`: back, forward, reload, share, open externally, close.
- `gadget`: preferred corner, visible portion, draggable, tilt.
- `timer`: mode, required seconds, pause behavior.
- `session`: mode, clear-on-close, retention policy.
- `analytics`: enabled, allowed events.
- `errors`: local error-page behavior and approved copy.

Unknown security-sensitive values are rejected. Invalid local configuration fails safely to documented defaults without granting access.

### 9.3 Example conceptual configuration

```json
{
  "schemaVersion": 1,
  "environment": "development",
  "rules": {
    "defaultAction": "in_app",
    "strictAllowlist": true,
    "allowlist": ["example.com", "*.news.example"],
    "blocklist": ["malware.example", "*.tracking.example"]
  },
  "theme": {
    "mode": "auto",
    "accent": "#8B84FF",
    "cornerRadius": 24,
    "glassIntensity": 0.72
  },
  "toolbar": {
    "back": true,
    "forward": true,
    "reload": true,
    "share": true,
    "openExternally": true,
    "close": true
  },
  "gadget": {
    "preferredCorner": "bottom-right",
    "visiblePortion": 0.1,
    "draggable": true,
    "tiltDegrees": 4
  },
  "timer": {
    "mode": "active_visible",
    "requiredSeconds": 10,
    "pauseWhenMinimized": true,
    "pauseWhenLoading": true
  },
  "session": {
    "mode": "isolated",
    "clearOnClose": true
  },
  "analytics": {
    "enabled": false,
    "events": ["link_opened", "page_loaded", "browser_closed"]
  }
}
```

This is conceptual; it is not the final schema. Production validation must reject invalid shapes and unknown security-sensitive values.

### 9.4 Versioning and signing

A published configuration includes:

- Application identifier.
- Environment.
- Configuration version.
- Schema version.
- Creation timestamp.
- Freshness/expiry policy.
- Canonical configuration payload.
- Signature.
- Key identifier.

Published versions are immutable. Rollback publishes a new version that references an earlier validated configuration; historical records are not rewritten. Phase 2 uses Ed25519 signing with a server-held private key and pinned public keys in the SDK. A signature proves origin and integrity, not that the content is safe; the SDK still validates values against its own policy.

### 9.5 Remote update behavior

1. Load last verified configuration.
2. Initialize immediately.
3. Fetch the latest configuration in the background.
4. Verify signature and schema.
5. Validate policy constraints.
6. Apply atomically.
7. Retain the previous valid version for rollback.

If fetching fails, use the cached verified configuration. Remote publishing cannot disable mandatory URL restrictions or enable privacy-sensitive analytics against consent.

## 10. Browser and gadget UX

### 10.1 Presentation states

- **Expanded browser:** browser is the primary surface; the host app is represented by a compact gadget.
- **Compact browser:** the browser becomes a small edge pill; the host app returns to its normal presentation.

These are distinct states and must remain consistent across platforms.

### 10.2 Gadget defaults

- Initial position: bottom-right.
- Visible portion: approximately 10 percent, configurable from 5 to 30 percent subject to touch-target and accessibility constraints.
- Tilt: approximately 4 degrees, configurable from 0 to 12.
- Dragging with corner snapping.
- Tap to expand/restore.
- Optional haptic feedback on snap.
- A grabber notch on the visible edge.
- Accessible alternatives to dragging.

### 10.3 Screens

- **Browser open:** glass toolbar, back/forward, visible URL pill with lock and domain, progress, overflow menu, web content, parked gadget, optional timer.
- **Gadget repositioning:** fully visible during drag, restrained rotation, increased elevation, snap on release.
- **Compact browser:** edge pill with site indicator, short title/domain, timer, expand control.
- **Toolbar menu:** bottom sheet/floating panel with reload, share, copy link, open externally, close. Hidden actions are inaccessible through other routes.
- **Blocked link:** restrained icon, "This link isn't available in this app.", concise reason, go back, external option only when policy permits.
- **Authentication redirect:** explanatory sheet, "Sign-in opens in your secure browser.", validated Continue action.
- **Offline:** local offline indicator, retry, optional external action, timer state, accessible details.
- **Completion:** progress completes, restrained confirmation, page remains open unless explicitly configured otherwise, Close remains available, completion event emitted once.
- **Dashboard:** overview, applications, rules, appearance, timer/rewards, sessions/privacy, analytics, versions, keys/team.
- **Configuration editor:** live preview, URL test box, effective-value source view, contrast warnings that block unsafe publishing.
- **Appearance preview:** themes, accent, glass opacity/blur, corner radius, toolbar layout, gadget corner/tilt/visible portion, animation style, accessibility warnings.

## 11. Public SDK API

Proposed TypeScript contract:

```typescript
export type WebbyRouteAction =
  | "in_app"
  | "external"
  | "system_auth"
  | "ask"
  | "block";

export type WebbyBrowserState =
  | "idle"
  | "loading"
  | "expanded"
  | "compact"
  | "closing"
  | "error";

export interface WebbyOpenOptions {
  timer?: {
    requiredSeconds?: number;
    pauseWhenMinimized?: boolean;
  };
  theme?: {
    mode?: "light" | "dark" | "auto";
    accent?: string;
  };
  source?: string;
}

export interface WebbyResult {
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

export interface Webby {
  init(options: {
    appKey: string;
    environment?: "development" | "production";
  }): Promise<void>;

  open(url: string, options?: WebbyOpenOptions): Promise<WebbyResult>;

  close(): Promise<void>;
  minimize(): Promise<void>;
  expand(): Promise<void>;

  setGadgetPosition(
    corner: "top-right" | "bottom-right"
  ): Promise<void>;

  isOpen(): Promise<boolean>;

  on(event: string, callback: (payload: unknown) => void): () => void;
}
```

The final contract must use strongly typed event payloads instead of `unknown`. The Phase 1A public-types package is the source of truth.

An `external` or `system_auth` decision makes `open()` resolve as a handoff result: `completed` is `false`, no timer starts, timing fields are zero, and `reason` is `handed_off_external` or `handed_off_auth`. For official authentication sessions, Webby sends the callback URL to the host through `onAuthReturn(callbackUrl)`. The host validates the callback and performs the token exchange; Webby never receives or stores tokens or credentials.

### 11.1 API rules

- Async native operations return promises or equivalent futures.
- Events carry session identifiers.
- Each browser session has a deterministic lifecycle.
- Close operations are idempotent.
- Navigation events distinguish main-frame from subframe navigation.
- Errors use stable machine-readable codes.
- Results distinguish policy blocks from network failures.
- All adapters follow the same behavioral contract.
- Unsupported operations return explicit `UNSUPPORTED_PLATFORM_FEATURE` errors.
- External/auth handoff results never start a timer and never imply viewing.
- `onAuthReturn` is emitted only for official authentication sessions and carries the callback URL for host-side token exchange.

### 11.2 Events

Required events:

- `onOpened`
- `onNavigated`
- `onTick`
- `onCompleted`
- `onClosed`
- `onBlocked`
- `onError`
- `onAuthReturn` (official authentication sessions only)

The Android MVP also supports minimize/expand lifecycle notifications where useful, but the shared contract is authoritative.

## 12. Timer and reward evidence

### 12.1 Timing modes

- **Visible time:** browser is visible and the app is foregrounded.
- **Active visible time:** visible time that also meets configured interaction and page-state requirements.

Neither mode proves human attention.

### 12.2 Pause conditions

The timer pauses when:

- The browser is minimized, if configured.
- The host app is backgrounded.
- The device locks.
- The page is loading.
- The page is offline.
- A required visibility condition is not met.
- The browser has an unrecoverable error.

### 12.3 Result model

The result includes session ID, final URL, qualifying seconds, required seconds, completion, closure reason, relevant timestamps, and optional verification reference.

It never includes page contents, form data, cookies, or credentials.

### 12.4 Server-side validation

A token generated only on the client cannot prove that a controlled or instrumented device behaved honestly.

For stronger validation:

1. The host app's backend creates a short-lived session challenge.
2. The SDK receives the session identifier and expiry.
3. The client reports eligible timing and lifecycle evidence.
4. The backend validates integrity, replay protection, expiry, and policy.
5. The backend issues its own signed eligibility decision.

Even this does not universally prove attention. Where an ad provider offers authoritative completion callbacks, integrate with the provider's mechanism. Webby validates session evidence; it does not guarantee that a user watched every second. A client-side `completed: true` must never be sufficient to grant a valuable reward.

## 13. Sessions and storage

Supported modes:

- **Isolated session:** use a dedicated storage context where the platform supports it; clear applicable Webby-owned data when the session ends. Default.
- **Persistent session:** retain Webby-owned storage according to the configured policy.
- **Per-domain session:** separate storage contexts only where the platform and implementation actually permit it.

Platform constraints:

- Android WebView and iOS WKWebView have different isolation primitives.
- Android may require dedicated processes, profiles, or storage management depending on OS versions and desired guarantees.
- iOS can use nonpersistent `WKWebsiteDataStore` for isolated browsing; persistent stores have different isolation and cleanup characteristics.
- Exact guarantees must be documented per platform. Do not claim perfect per-domain isolation when the implementation cannot enforce it.

Webby never reads host-app cookies or copies them into the embedded browser. Cleanup clears only Webby-owned storage, cancels timers and tasks, releases resources, flushes permitted analytics, and retains no page content.

## 14. Analytics and privacy

Analytics are opt-in and consent-aware.

Event catalog:

- `link_opened`
- `link_blocked`
- `link_sent_external`
- `page_loaded`
- `time_on_link`
- `bounce`
- `timer_completed`
- `timer_abandoned`
- `browser_minimized`
- `browser_expanded`
- `browser_closed`
- `error_shown`

Example event:

```json
{
  "eventId": "uuid",
  "appId": "app-id",
  "sessionId": "session-id",
  "eventName": "page_loaded",
  "timestamp": "2026-10-20T08:00:00Z",
  "domain": "example.com",
  "durationMs": 840,
  "configVersion": 12
}
```

Privacy requirements:

- No page content, cookies, form inputs, or passwords.
- No full URL path or query string by default.
- Pseudonymous identifiers only when needed.
- Configurable retention and deletion.
- Consent-aware collection.
- A remote configuration cannot override applicable consent.

Dashboard metrics include opens, unique anonymous sessions, average qualifying time, bounce rate, completion rate, top domains, blocked-navigation counts, error rates, navigation funnels, and configuration version adoption.

## 15. Cloud and dashboard

### 15.1 Services

- API gateway: authentication, rate limits, app identification, routing.
- Configuration service: drafts, published versions, schema validation, signing, cached delivery.
- Event ingestion: approved event batches, size/schema/rate limits.
- Aggregation worker: asynchronous daily and per-application aggregates.
- Verification service: optional session-evidence validation.
- Dashboard backend: teams, roles, configuration workflow, reporting.

### 15.2 Initial stack

| Layer | Recommendation |
|---|---|
| Dashboard | React + TypeScript |
| Dashboard API | Node.js or Bun |
| Database | PostgreSQL |
| Cache | Redis only where justified |
| Event queue | Managed queue or durable queue service |
| Object storage | Optional exports/artifacts |
| Deployment | Containerized services |
| Monitoring | Structured logs, metrics, tracing, error alerts |

Start as a modular monolith. Do not create many services before traffic and team size justify them.

### 15.3 Data model

Core entities: `users`, `teams`, `team_members`, `applications`, `application_keys`, `config_drafts`, `config_versions`, `routing_rules`, `event_batches`, `browser_events`, `daily_aggregates`, `verification_sessions`, `audit_logs`.

Indexes: applications by team; configuration versions by app and environment; events by app and timestamp; events by session; aggregates by app, date, and domain. Partition high-volume event tables by time only when volume requires it.

### 15.4 Publishing workflow

1. Edit a draft.
2. Validate the schema.
3. Test URL rules against sample cases.
4. Preview appearance.
5. Highlight security-sensitive changes.
6. Publish.
7. Sign the version.
8. SDKs fetch and validate it.
9. Report adoption and failures.
10. Roll back to a previous valid configuration if needed.

### 15.5 Editor guardrails

- The URL pill and lock icon cannot be hidden.
- "Open externally" cannot be removed from authentication redirects.
- Authentication redirect wording is not editable.
- Contrast failures block publishing.
- Security-sensitive changes are highlighted.
- The dashboard shows the effective value and source of each setting.

## 16. Security architecture

Key separation:

- **Public app key:** identifies an application; carries no privileged authority.
- **Server credential:** trusted backends only.
- **Configuration signing key:** held by the signing service.
- **Verification credentials:** trusted servers only; never embedded as reusable mobile secrets.

Browser security:

- HTTPS by default; cleartext blocked unless a documented exception.
- Certificate errors fail closed.
- Untrusted downloads blocked by default.
- Camera, microphone, and location denied unless explicitly authorized.
- Navigation re-evaluated after redirects.
- JavaScript bridges disabled for arbitrary third-party pages; if required, restricted to trusted origins with minimum capability and origin rechecks.
- External handlers invoked only after scheme and destination validation.

Threat model:

| Threat | Mitigation |
|---|---|
| Malicious URL | Parsed URL validation and mandatory policy |
| Hostname spoofing | Canonical host matching and fixtures |
| Config tampering | Signature and schema verification |
| Leaked public key | No privileged authority attached |
| Replayed events | Event IDs, expiry, idempotency |
| Forged client timer | Server evidence validation; no proof claims |
| Malicious JavaScript bridge | Disabled by default, origin-restricted |
| Analytics abuse | Rate limits and payload validation |
| Stale remote configuration | Versioning, expiry, rollback |
| Cross-app data leakage | Explicit isolation and platform tests |

## 17. Errors

Stable codes:

- `INVALID_URL`
- `BLOCKED_BY_POLICY`
- `REQUIRES_SYSTEM_AUTH`
- `UNSUPPORTED_SCHEME`
- `NAVIGATION_FAILED`
- `SSL_ERROR`
- `NETWORK_OFFLINE`
- `NAVIGATION_TIMEOUT`
- `CONFIG_INVALID`
- `CONFIG_SIGNATURE_INVALID`
- `UNSUPPORTED_PLATFORM_FEATURE`
- `SESSION_CLOSED`
- `VERIFICATION_FAILED`

Each error has a stable code, a safe user-facing message, and optional safe diagnostics. Sensitive information is never sent to the website or analytics.

## 18. Testing and quality gates

Testing is a permanent project standard. The authoritative plan, budgets, results, bugs, and flake log live in `docs/testing/`. Every feature ships with tests; every security decision has a test; every user-visible transition has a performance budget and screenshot/golden test.

Required test layers:

- **Unit:** URL normalization, rule precedence, scheme restrictions, config validation, signature verification, timer accounting with a fake clock, event deduplication, result contracts, state transitions, fuzzing and property tests.
- **UI and E2E:** open/close, redirects, blocked and auth routes, special schemes, popups, downloads, permissions, cookie isolation, drag/snap, compact/expanded, keyboard, rotation, insets/cutouts, lifecycle, process death, renderer crash, accessibility, themes, reduced motion, and screenshot goldens.
- **Animation/UX:** Macrobenchmark and Perfetto traces for every user-visible transition with explicit jank/dropped-frame budgets and keyframe assertions. Physical-device results are required before claiming a frame-rate pass.
- **Memory/stress:** leak checks, 200-cycle memory trend, bitmap/listener/WebView teardown, large pages, low-memory callbacks, rapid actions, randomized state fuzzing with replayable seeds, network chaos, hostile pages, and soak runs.
- **Integration/fixture parity:** every adapter; identical URL decision fixtures run against TypeScript, Kotlin, and Swift engines.

Results are recorded in `docs/testing/test-report.md` as `PASS`, `FAIL`, `SKIPPED (reason)`, or `UNVERIFIED (what is needed)`. Nothing is silently skipped. Failing, flaky, or unexplained unverified tests block the phase gate. Device coverage must include supported Android API levels, iOS versions, screen sizes, and memory-constrained devices. Emulator performance numbers are not accepted as physical-device evidence.

## 19. Delivery roadmap

### Phase 0 — Technical validation

Build throwaway-quality but clean Android and iOS prototypes that prove the floating interaction, host snapshot/compact view, state machine, dragging, snapping, expand, minimize, and close. Write `docs/architecture/phase0-report.md` with honest findings and feasibility verdicts. Testing: Android emulator functional evidence and the Phase 0 test report; physical-device frame rate remains `UNVERIFIED`. No dashboard or cloud.

### Phase 1A — Shared contracts

Config schema, public types, TypeScript reference rules engine, mandatory auth-policy module, cross-platform fixture table, API docs. Testing: fixture parity, parser fuzz/property tests, policy invariants, and schema validation.

### Phase 1B — Android MVP

Kotlin SDK, rules port, config, browser controller, floating UI, timer, sessions, local error pages, sign-in routing, lifecycle hooks, demo app, unit and instrumented tests. Testing: full Android unit, E2E, UX, memory, stress, accessibility, lifecycle, and security suites per `docs/testing/PLAN.md`.

### Phase 1C — HTML screen gallery

Static, dependency-free gallery for all screens in Webby and Clear themes with the interactions needed to review the design. Testing: visual regression, state coverage, and accessibility checks.

### Phase 1D — Demo store

Offline-capable HTML5/Capacitor e-commerce demo with a single `LinkOpener` adapter boundary, BaselineAdapter, WebbyAdapter seam, test lab, static test sites, and a mock verification backend. Testing: adapter contracts, redirect/auth/network chaos, and local test-server fixtures.

### Phase 2 — Cloud and dashboard v1

Signed remote configuration, immutable versions, rollback, offline fallback, dashboard overview/rules/appearance/versions/keys/team, effective-value explainer, URL simulator. Testing: API contracts, signatures/rollback, precedence, offline fallback, and dashboard E2E.

### Phase 3 — iOS core

Swift parity with the validated contract, WKWebView presentation, scene/safe-area/keyboard handling, CryptoKit verification, system auth sessions, demo app, platform differences. Testing: shared fixtures, XCTest/XCUITest, physical-device animation budgets, memory, and lifecycle.

### Phase 4 — Framework adapters

React Native, Flutter, Capacitor thin wrappers and cross-adapter contract tests. Testing: per-adapter contract, integration, lifecycle, and performance suites.

### Phase 5 — Analytics, privacy, verification

Consent-aware ingestion, aggregation, exports, retention/deletion, server-side evidence validation. Testing: privacy invariants, consent, deduplication, load, and verification failure cases.

### Phase 6 — Docs and release

Docs site, API reference, config reference, rules cookbook, theming guide, non-goals page, platform limitations, privacy, security model, migration notes, samples, CI, versioned releases, brand assets. Testing: docs examples, install smoke tests, CI matrix, and release regression suite.

## 20. MVP Definition of Done

The MVP is ready for external developer testing when:

1. A developer can integrate the SDK into a sample Android application.
2. A tap opens an allowed link in the floating browser.
3. The host app transitions into its compact representation.
4. The gadget can be dragged and snapped to supported corners.
5. The browser can expand, minimize, and close.
6. The host app restores its previous state.
7. Blocked links cannot bypass rules through redirects.
8. Mandatory authentication flows do not load in the embedded WebView.
9. The timer pauses and resumes according to policy.
10. Closing returns a deterministic result.
11. Invalid local configuration fails safely.
12. The UI remains usable with reduced motion and accessibility settings.
13. Behavior is correct during backgrounding, network loss, and navigation failure.
14. Automated tests cover the main lifecycle and security decisions, with results recorded in `docs/testing/test-report.md`.
15. The full test suite has no unexplained failures, skips, or unverified claims; physical-device performance evidence is recorded where required.
16. Known platform limitations are documented.

## 21. Platform reality checklist

Before claiming parity, verify and document:

- Android minimum and target SDK versions and WebView provider behavior.
- iOS minimum deployment target, WKWebView limitations, scene handling, and keyboard behavior.
- Exact storage-isolation guarantees per mode and platform.
- Snapshot cost, memory pressure, and host-cooperation requirements.
- Whether a host-provided compact view is required instead of a snapshot.
- Behavior under rotation, multi-window, picture-in-picture, split-screen, and process death.
- Certificate-error, download, popup, and external-handler behavior.
- Accessibility behavior with TalkBack, VoiceOver, switch control, and reduced motion.
- Network loss and offline error-page behavior.

## 22. Open product decisions

- Trademark and domain ownership (product name is Webby).
- Whether analytics are included in a free tier.
- Whether server-backed verification ships in the Android MVP or after it.
- Approved token values for the Midnight, Frost, Ember, Mono, and Contrast presets.
- Final public application-key format and key rotation process.
- Supported Android and iOS version floors.
- Data-retention defaults and regional hosting requirements.
