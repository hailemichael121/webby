# rules-engine

**Status:** Phase 1A TypeScript reference implemented.

Deterministic TypeScript reference implementation of the Webby URL policy pipeline. Native engines must match the shared behavior and fixtures; this package does not by itself prove native parity.

## API

```typescript
import {
  evaluateUrl,
  evaluateRedirectChain,
  normalizeUrl,
  matchMandatoryAuth,
} from "@webby/rules-engine";
```

`evaluateUrl(url, config?)` returns `PolicyDecision` with `action`, `normalizedUrl` (`null` when blocked), `reason`, `matchedRule` (`id` and `kind`), and an optional stable `errorCode`.

`evaluateRedirectChain(startUrl, redirectTargets, config?)` re-evaluates every hop, stops at the first non-`in_app` decision, and returns the evaluated `hops` plus `finalDecision`.

## Pipeline and precedence

1. Parse and normalize; malformed values block.
2. Mandatory authentication policy selects `system_auth` and cannot be overridden.
3. Application blocklist blocks.
4. Strict allowlist refusal blocks.
5. Explicit routing rules select an action.
6. The configured default action applies.

When multiple routing rules match, the most restrictive action wins:

```text
block (5) > ask (4) > system_auth (3) > external (2) > in_app (1)
```

Ties prefer the longer path prefix, then an exact host over a subdomain match, then the earlier rule. Path prefixes are segment-aware and percent-decoded. Host matching uses parsed canonical hosts, never raw string suffixes. Explicit `*.subdomain` patterns never match the apex.

## Normalization and schemes

- HTTPS only for in-app navigation; scheme and host are canonicalized with WHATWG URL.
- Trailing host dots and default port 443 are removed.
- Userinfo, missing hosts, malformed percent escapes, whitespace/control text, nonstandard HTTPS ports, and cleartext HTTP are rejected.
- `mailto:`, `tel:`, and `sms:` are validated hostless external handoffs and are never loaded in-app.
- `intent:`, `file:`, `javascript:`, `data:`, `blob:`, `about:`, and unknown schemes are blocked with `UNSUPPORTED_SCHEME`.
- The mandatory authentication policy is versioned in `src/mandatory-auth.ts` and covers explicit Google, Apple, and Facebook host/path-prefix endpoints.

## Tests

From the repository root:

```bash
pnpm run test:rules
node --test packages/rules-engine/test/*.test.ts
pnpm test                  # all package tests plus typecheck
```

The suite includes every shared fixture in `@webby/test-fixtures`, redirect-chain tests, mandatory-policy tests, and a deterministic 5000-case fuzz run.

```bash
WEBBY_FUZZ_SEED=0x1234 node --test packages/rules-engine/test/fuzz.test.ts
```

The default seed is fixed; assertion messages always include the active seed, case index, and URL.

## Known limitations

- Kotlin/Swift parity has not been implemented or verified.
- There is no network, WebView, popup UI, or timing implementation here.
- The engine validates URLs and policy decisions; it does not fetch, render, or verify content.
- Optional advanced path patterns and regex rules from the product spec are not implemented in Phase 1A.
- Configuration signature verification is Phase 2 work and is not implemented or claimed.
