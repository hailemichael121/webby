# Native iOS Example

**Status:** Not started. Phase 0 prototype, then Phase 3 demo.
**Prerequisite:** macOS with Xcode.

Phase 0 prototype requirements mirror Android where platform reality permits:

- WKWebView and UIViewController containment.
- Host compact representation using a snapshot or dedicated mini view.
- Safe-area, keyboard, rotation, and scene handling.
- Drag, snap, expand, minimize, and close with a logged explicit state machine.
- Honest notes on multiple scenes and host cooperation.

The compact host view must not assume the arbitrary live host UI can be resized.

TODO(webby): implement only when a macOS environment is available. Do not fabricate iOS build or frame-rate results from Linux.
