# services/

Webby Cloud control-plane services.

| Directory | Responsibility | Phase |
|---|---|---|
| `config/` | Configuration drafts, immutable versions, signing, rollback | 2 |
| `ingestion/` | Consent-aware event ingestion with limits and deduplication | 5 |
| `aggregation/` | Asynchronous daily and per-domain aggregates | 5 |
| `verification/` | Optional server-side validation of reward-session evidence | 5 |

Start with the modular backend in `apps/api`. Do not split these into independently deployed services until traffic and team size justify it.

TODO(webby): no cloud code before the native interaction and shared contracts are validated.
