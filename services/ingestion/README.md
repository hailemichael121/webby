# Event Ingestion Service

**Status:** Not started. Planned for Phase 5.

Responsibilities:

- Accept opt-in, consent-aware batches of approved analytics events.
- Enforce schema, size, and rate limits.
- Use idempotency keys to reject replayed batches.
- Store bounded queues and send invalid batches to dead-letter handling.
- Retain only approved fields: event ID, app ID, session ID, event name, timestamp, domain, duration, and config version.
- Never ingest page content, cookies, form inputs, passwords, or full URLs by default.
- Support configurable retention and deletion procedures.

TODO(webby): implement after signed configuration and the Android SDK are stable.
