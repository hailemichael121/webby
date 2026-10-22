# public-types

**Status:** Phase 1A TypeScript reference implemented.

TypeScript source of truth for the public SDK contract. The package contains types, runtime constants, a stable error class, and a zero-timing handoff helper. It does not implement an SDK runtime, WebView, state machine, or native adapter.

## Contract

- `Webby`: `init`, `open`, `close`, `minimize`, `expand`, `setGadgetPosition`, `isOpen`, typed `on`, and `onAuthReturn`.
- `WebbyResult`: session ID, final URL, qualifying seconds, required seconds, completion, left-early state, and stable reason.
- Handoffs: `createHandoffResult()` produces `completed: false`, `leftEarly: false`, zero timing, and `handed_off_external` or `handed_off_auth`.
- Events: `opened`, `navigated`, `tick`, `completed`, `closed`, `blocked`, `error`, and `auth_return`, each with a strongly typed payload. Navigation payloads distinguish main-frame from subframe. Every event carries a session identifier where a session exists.
- Errors: `WebbyError` carries one of the stable codes in `WEBBY_ERROR_CODES` and a sanitized safe message.
- Runtime tables: `WEBBY_EVENT_NAMES`, `WEBBY_ERROR_CODES`, and `WEBBY_ERROR_MESSAGES`.

No public event payload uses `unknown`, and public declarations have doc comments.

## Commands

From the repository root:

```bash
pnpm install
pnpm run test:types        # node --test against TypeScript sources
pnpm run typecheck         # tsc --noEmit for every package
pnpm test                  # all package tests plus typecheck
```

Direct runner:

```bash
node --test packages/public-types/test/*.test.ts
```

## Known limitations

- Native Android and iOS SDK implementations do not exist in this package.
- `onAuthReturn` is a typed contract only; callback validation and token exchange belong to the host app.
- Timer behavior is a measurement contract, not proof of attention or content consumption.
- Native parity for these types is `UNVERIFIED`.
