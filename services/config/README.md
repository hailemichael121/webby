# Configuration Service

**Status:** Not started. Planned for Phase 2.

Responsibilities:

- Store drafts and immutable published configuration versions.
- Validate schemas and policy constraints before signing.
- Sign canonical payloads with a server-held Ed25519 private key.
- Serve cached configurations to SDKs.
- Support rollback by publishing a new version that references an earlier validated payload.
- Track adoption and verification failures.
- Audit every publication and rollback.

Precedence served to clients:

1. Mandatory SDK security policy.
2. Locked local fields.
3. Last verified remote configuration.
4. Unlocked local configuration.
5. Safe SDK defaults.

Remote v1 overrides only an explicit allowlist of fields. It cannot weaken mandatory URL policy, disable the URL pill or lock, remove external handling for auth redirects, or enable analytics against consent.

TODO(webby): implement alongside the Phase 2 dashboard API.
