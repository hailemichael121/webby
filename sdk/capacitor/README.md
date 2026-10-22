# Webby SDK — Capacitor

**Status:** Not started. Planned for Phase 4.

Thin TypeScript plugin and native bridge over the Android and iOS cores.

- Forward calls and events only.
- No browser, rules, timer, or security logic in the plugin.
- Typed API consistent with `packages/public-types`.
- Explicit `UNSUPPORTED_PLATFORM_FEATURE` errors.
- Shared adapter contract tests.

This adapter is the eventual integration for `examples/demo-store`.

TODO(webby): build after native cores are stable. Document a five-line integration.
