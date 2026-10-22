# Database Migrations

**Status:** Not started. Planned for Phase 2.

PostgreSQL migrations for users, teams, applications, keys, configuration drafts and immutable versions, routing rules, event batches, browser events, aggregates, verification sessions, and audit logs.

Rules:

- Configuration versions are immutable after publication.
- Rollback creates a new publication record.
- High-volume event partitioning is considered only when operational volume warrants it.
- Migrations must be reviewable, reversible where practical, and tested against a clean database.

TODO(webby): choose and document the migration tool in Phase 2.
