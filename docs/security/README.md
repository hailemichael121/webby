# Security Documentation

**Status:** Threat model defined in the specification; implementation evidence pending.

Security topics to document and test as code lands:

- Hostname spoofing, userinfo, punycode/IDN, trailing dots, and ports.
- Redirect chains landing on blocked or authentication domains.
- Special-scheme handling and OS handoff.
- JavaScript bridge exposure and trusted-origin enforcement.
- Cleartext blocking, certificate failure behavior, downloads, and permissions.
- Configuration tampering, signature verification, freshness, and rollback.
- Mandatory auth-policy integrity and non-removability.
- Session storage leakage and exact isolation guarantees.
- Analytics replay, rate limiting, consent, and data minimization.
- Reward evidence and the limits of client-side proof.

Every security decision needs a test. The threat-model table is in [../SPEC.md](../SPEC.md) §16.

TODO(webby): add dated review findings with severity, failing test, and fix. Never overstate guarantees.
