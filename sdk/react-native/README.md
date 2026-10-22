# Webby SDK — React Native

**Status:** Not started. Planned for Phase 4.

Thin TypeScript API and native module over the Android and iOS cores.

- Forward calls and events only.
- No browser, rules, timer, or security logic in the wrapper.
- Strongly typed event payloads from `packages/public-types`.
- Explicit `UNSUPPORTED_PLATFORM_FEATURE` errors.
- Shared adapter contract tests.

TODO(webby): build after native cores are stable. Document a five-line integration.
