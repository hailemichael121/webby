# test-fixtures

**Status:** Phase 1A TypeScript reference implemented.

Cross-platform URL decision fixtures in `fixtures.json`. The TypeScript reference runs them from `@webby/rules-engine`; Kotlin, Swift, and adapter parity are not implemented yet.

## Contents

- `fixtures.json`: versioned table with a baseline policy and fixtures containing `id`, `url`, optional `config`, optional `redirectTargets`, `expectedAction`, optional `expectedReason`, optional `expectedErrorCode`, optional `expectedNormalizedUrl`, and coverage `tags`.
- `fixture.schema.json`: JSON Schema draft 2020-12 for the table.
- `src/index.ts`: typed loader (`fixtureTable`, `fixtures`, `defaultFixtureConfig`) and TypeScript entry types.

Coverage includes hostname spoofing, userinfo tricks, IDN/punycode/confusables, uppercase and trailing dots, ports, path prefixes and wildcards, redirect chains, special schemes, Google/Apple/Facebook authentication, strict allowlists, blocklists, default actions, and conflicting-rule precedence.

## Runner

From the repository root:

```bash
pnpm run test:fixtures      # validates the table and schema
pnpm run test:rules         # runs every fixture through the TypeScript engine
pnpm test                   # all package tests plus typecheck
node --test packages/rules-engine/test/fixtures.test.ts
```

A fixture failure reports the fixture `id`, URL, expected and actual action/reason/error code, and matched rule.

## Native parity

Native parity is **not available** in this repository. No Kotlin or Swift engine exists yet, and no native run of these fixtures has been recorded. The table is the source of truth for the future parity work; reading it from another platform is not itself parity. Do not claim Phase 1A fixture parity or a phase-gate pass until native engines run this table with recorded results.

## Known limitations

- Only the TypeScript reference runner exists.
- Fixtures cover URL decisions only, not UI, timing, storage, or network behavior.
- No fixture generation or update approval workflow exists yet.
