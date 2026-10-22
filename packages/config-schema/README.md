# config-schema

**Status:** Phase 1A TypeScript reference implemented.

Versioned JSON Schema draft 2020-12 for Webby `schemaVersion` 1 plus validation, fail-closed fallback, and eligible remote override handling.

## Files and API

- `config.schema.json` / `configSchema`: strict schema for `rules`, `theme`, `toolbar`, `gadget`, `timer`, `session`, `analytics`, and `errors`.
- `validateConfig(input)`: `{ ok: true, config }` or `{ ok: false, errors }`; never leaks exceptions or echoes input values.
- `parseConfigOrFallback(input)`: returns a materialized config, `usedFallback`, and safe errors.
- `resolveEffectiveConfig(local, remote, options)`: validates local config, reapplies the safe fallback if needed, applies eligible remote leaves, and reports provenance plus rejected paths.
- `applyEligibleRemoteOverrides(local, remote, options)`: lower-level remote merge with the same restrictions.
- `SAFE_DEFAULT_CONFIG`: fail-closed URL rules (strict allowlist, empty allowlist, default `block`) with usable appearance and timer defaults.

Every object in the schema sets `additionalProperties: false`. Unknown keys, malformed host patterns, invalid enums, and out-of-range values are rejected.

## Remote restrictions

- Remote values cannot override `schemaVersion`, `environment`, `rules`, `session.mode`, or `session.clearOnClose`.
- Developer `lockedPaths` are rejected with a `locked` reason.
- `analytics.enabled: true` is rejected unless `analyticsConsent: true` is passed.
- An invalid remote payload is rejected as a whole, with no partial application.
- Provenance is reported as `local`, `remote`, or `default` for each effective leaf path.

This is local merge behavior only. Remote fetching, signature verification, publishing, and rollback are Phase 2 and are not implemented or claimed.

## Commands

From the repository root:

```bash
pnpm install
pnpm run test:config
node --test packages/config-schema/test/*.test.ts
pnpm test                  # all package tests plus typecheck
```

## Known limitations

- No remote configuration transport or signature verification.
- No dashboard or provenance UI.
- Host patterns in the schema are ASCII/punycode; the URL engine can normalize Unicode hosts, but configuration should use canonical punycode.
- Content security is limited to schema shape and documented merge restrictions; this package does not enforce runtime browser behavior.
