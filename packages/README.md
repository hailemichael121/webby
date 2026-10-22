# packages/

Shared contracts consumed by every SDK and by the dashboard.

| Package | Responsibility | Status |
|---|---|---|
| `config-schema/` | Versioned JSON configuration schema and safe validation/fallback | Phase 1A TypeScript reference implemented |
| `public-types/` | Public API types, error codes, and strongly typed event payloads | Phase 1A TypeScript reference implemented |
| `rules-engine/` | TypeScript reference URL policy engine | Phase 1A TypeScript reference implemented |
| `test-fixtures/` | Shared URL decision fixtures for every platform | Phase 1A TypeScript reference implemented; native parity UNVERIFIED |

The shared packages define behavior. Native implementations must match them; wrappers must not reimplement them.

Tooling is established at the repository root with pnpm workspaces, Node's built-in test runner against TypeScript sources, and a no-emit TypeScript typecheck. Run `pnpm install`, `pnpm test`, and `pnpm run typecheck` from the repository root. Native fixture parity remains unverified until Kotlin and Swift engines run the shared table.
