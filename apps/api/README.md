# Webby API Host

**Status:** Not started. Planned for Phase 2.
**Approach:** modular monolith over PostgreSQL.

The API host exposes dashboard and SDK endpoints for application registration, configuration retrieval, publishing, rollback, event ingestion, analytics, team access, and optional verification.

Initial data entities: users, teams, team memberships, applications, application keys, configuration drafts, immutable configuration versions, routing rules, and audit logs.

Requirements:

- Rate limiting, input validation, and audit logging on every privileged endpoint.
- Public application keys identify an app but carry no privileged authority.
- Configuration versions are signed with Ed25519 and never rewritten after publication.
- Rollback publishes a new version referencing an earlier validated payload.
- No extra microservices before operational need is demonstrated.

TODO(webby): add database schema, migrations, and endpoints in Phase 2.
