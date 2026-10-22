# Verification Service

**Status:** Not started. Planned for Phase 5. Optional.

This service validates reward-session evidence. It does not prove that a person paid attention.

Flow:

1. The host app's backend creates a short-lived session challenge.
2. The SDK receives a session identifier and expiry.
3. The client reports eligible timing and lifecycle evidence.
4. The service validates integrity, replay protection, expiry, and policy.
5. The host backend receives Webby's signed eligibility decision and makes its own reward decision.

Requirements:

- Never embed a reusable secret in a mobile app.
- Treat client-only `completed` flags as untrusted.
- Document integration with provider-side completion callbacks where available.
- Use precise language: validate session evidence, not guarantee attention.

TODO(webby): implement after the Android MVP. The interface may be designed earlier.
