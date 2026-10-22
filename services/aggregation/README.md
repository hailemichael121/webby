# Aggregation Service

**Status:** Not started. Planned for Phase 5.

Asynchronously produces daily and per-application aggregates from accepted events:

- Opens and unique anonymous sessions.
- Average qualifying time per link.
- Bounce and completion rates.
- Top domains and blocked-navigation counts.
- Error rates and navigation funnels.
- Configuration version adoption.

Aggregates support the dashboard and CSV export. Retention and deletion must propagate through aggregate data according to the documented policy.

TODO(webby): implement with ingestion and document aggregation windows and backfill behavior.
