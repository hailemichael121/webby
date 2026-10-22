# Platform Limitations

**Status:** Empty pending Phase 0 and implementation evidence.

This directory will document exactly what each platform can and cannot guarantee, including:

- Android WebView storage isolation options and their OS-version constraints.
- iOS WKWebView data-store behavior, persistent versus nonpersistent.
- Whether per-domain isolation is available or only approximated.
- Snapshot limitations, scene/activity behavior, rotation, keyboard, and multi-window.
- Download, popup, certificate, and permission behavior.
- Accessibility feature support and known gaps.
- Minimum supported OS and framework versions.

Rules:

- Document observed behavior with device/OS versions.
- Do not claim isolation or security the implementation cannot enforce.
- Mark untested behavior as unverified, not as supported.
- Update this directory whenever a phase discovers a limitation.
