# Webby — Brand, Design, and UI Rules

**Status:** Design baseline for Phase 0/1 prototypes
**Default product theme:** Webby (midnight navy, periwinkle accent)
**Light alternative:** Clear (light, blue accent)

This document defines the starting visual system. Native implementation may adapt dimensions to platform conventions, but the hierarchy, contrast rules, and interaction semantics are part of the product contract.

---

## 1. Design principles

1. **The website is the content.** Browser chrome is quiet and legible; it never competes with the page.
2. **One continuous transition.** Expanding the browser and compacting the host app should read as a single physical move.
3. **Glass with restraint.** Use translucency for hierarchy and atmosphere, not decoration. Never sacrifice contrast for the effect.
4. **The gadget is an object.** It has weight, a resting tilt, an edge, and a grabber. It is a compact host representation, not a resized live app.
5. **Accessible by default.** Reduced motion, reduced transparency, high contrast, large text, and screen readers are supported, not patched in later.
6. **No false affordances.** Controls that appear available are available; hidden policy actions cannot be reached through another route.

## 2. Default theme: Webby

| Token | Value |
|---|---|
| Background | `#070D1F` |
| Surface (dark glass tint) | `rgba(255,255,255,0.07)` |
| Raised surface | `#14203D` |
| Page / logo tile | `#F7F6FE` |
| Accent (text-safe) | `#8B84FF` |
| Strong accent (fills and mark) | `#6E69FC` |
| Primary text | `#F7F6FE` |
| Secondary text | `#BEC1D2` |
| Divider | `#26314D` |
| Border | `#3B455C` |
| Glass radius | 20–28 px/logical units |
| Toolbar height | 52–60 logical units, excluding safe-area inset |
| Motion | 180–320 ms |
| Gadget tilt | 0–12 degrees; default 4 |
| Gadget visible portion | 5–30%; default 10% |
| Gadget corners | Bottom-right default; top-right supported |

Webby's mood is deep, cool, and calm: midnight-navy glass lit by a soft periwinkle accent. The logo's white page is the brightest surface and should stay rare in chrome.

## 3. Design token contract

These names are semantic. Platform implementations should map them to native colors, materials, and dynamic type rather than hard-code literals in components.

```css
:root {
  /* Webby defaults */
  --color-bg: #070D1F;
  --color-surface: rgba(255, 255, 255, 0.07);
  --color-surface-raised: #14203D;
  --color-surface-light: rgba(255, 255, 255, 0.68);
  --color-page: #F7F6FE;
  --color-accent: #8B84FF;
  --color-accent-strong: #6E69FC;
  --color-text: #F7F6FE;
  --color-text-secondary: #BEC1D2;
  --color-divider: #26314D;
  --color-border-light: rgba(255, 255, 255, 0.24);
  --color-border-subtle: rgba(255, 255, 255, 0.12);
  --color-danger: #FFB2A8;
  --color-success: #A8D5B5;

  --radius-glass-min: 20px;
  --radius-glass-max: 28px;
  --toolbar-height-min: 52px;
  --toolbar-height-max: 60px;
  --motion-fast: 180ms;
  --motion-base: 240ms;
  --motion-slow: 320ms;

  --gadget-visible-default: 10%;
  --gadget-tilt-default: 4deg;
  --gadget-tilt-max: 12deg;

  --space-1: 4px;
  --space-2: 8px;
  --space-3: 12px;
  --space-4: 16px;
  --space-5: 24px;
  --space-6: 32px;
}
```

Additional semantic requirements:

- `--color-text` and `--color-text-secondary` must be tested against the actual glass composite, not just the background token.
- `--color-accent` is for indicators and emphasis, not for long body text. Accent-colored text must meet 4.5:1; presets whose accent fails that threshold may use the accent only for non-text UI that meets 3:1.
- Borders are 1 physical hairline where supported.
- Elevation is a soft shadow plus a lighting edge, not a heavy drop shadow.

## 4. Theme presets

All preset values are provisional until visual review. Token approval also requires a contrast check against the preset background and the composite glass surface. The checks below use WCAG 2.x relative luminance and assume the translucent surface is composited over the preset background. Chrome text over arbitrary web content still requires a contrast scrim.

| Preset | Mode | Accent | Status |
|---|---|---|---|
| Webby | Dark | `#8B84FF` periwinkle | Approved default baseline |
| Clear | Light | `#3B6CFF` blue | Conditionally approved; accent restricted to UI graphics, not normal text |
| Midnight | Dark | `#8A7CFF` violet | Approved as provisional |
| Frost | Light | `#0E9F96` teal | Not approved; accent fails the 3:1 UI threshold on background |
| Ember | Dark | `#FF9F43` amber | Approved as provisional |
| Mono | Neutral dark | `#C7CBD1` silver | Approved as provisional |
| Contrast | High contrast | `#FFD400` yellow | Approved as provisional; solid surfaces, no blur |

### 4.1 Webby and Clear

**Webby** remains the default dark theme from §2.

**Clear** starting values:

| Token | Provisional value |
|---|---|
| Background | `#F6F7FA` |
| Surface | `rgba(255,255,255,0.68)` |
| Accent | `#3B6CFF` |
| Primary text | `#11141A` |
| Secondary text | `#586273` |
| Border light | `rgba(255,255,255,0.92)` |
| Border subtle | `rgba(17,20,26,0.12)` |

Clear's accent measures 4.11:1 against its background, below the 4.5:1 normal-text threshold but above the 3:1 UI-graphics threshold. Accent-colored text is therefore not approved; accent fills, icons, focus indicators, and decorative emphases are acceptable. If accent text is required later, define a darker text-safe accent token.

### 4.2 Midnight

| Token | Provisional value |
|---|---|
| Background | `#080B1A` |
| Surface | `rgba(255,255,255,0.07)` |
| Accent | `#8A7CFF` |
| Primary text | `#F2F5FF` |
| Secondary text | `#A5AEC6` |
| Composite surface | `#191C2A` |

Primary, secondary, and accent tokens pass 4.5:1 against both background and composite surface.

### 4.3 Frost

Frost intentionally uses a higher blur than the other presets.

| Token | Provisional value |
|---|---|
| Background | `#EAF4F8` |
| Surface | `rgba(255,255,255,0.60)` |
| Accent | `#0E9F96` |
| Primary text | `#0E1424` |
| Secondary text | `#5A6479` |
| Composite surface | `#F7FBFC` |

Primary and secondary text pass. The accent measures **2.93:1** against the background and **3.14:1** against the composite surface, so it fails the 3:1 UI threshold on background and misses the 4.5:1 text threshold on both. Frost is not approved until its accent is adjusted. Candidate `#087A74` measures 4.64:1 on background and 4.98:1 on surface, but it is not adopted here without design approval.

### 4.4 Ember

| Token | Provisional value |
|---|---|
| Background | `#120C08` |
| Surface | `rgba(255,255,255,0.08)` |
| Accent | `#FF9F43` |
| Primary text | `#FBF3EA` |
| Secondary text | `#BFA99A` |
| Composite surface | `#251F1C` |

Primary, secondary, and accent tokens pass 4.5:1 against both background and composite surface.

### 4.5 Mono

| Token | Provisional value |
|---|---|
| Background | `#0E0E10` |
| Surface | `rgba(255,255,255,0.08)` |
| Accent | `#C7CBD1` |
| Primary text | `#F5F5F5` |
| Secondary text | `#9A9EA5` |
| Composite surface | `#212123` |

Primary, secondary, and accent tokens pass 4.5:1 against both background and composite surface.

### 4.6 Contrast

The Contrast preset is not simply a darker version. It must use opaque surfaces, disable blur and specular decoration, use a strong 2 px border and focus indicator, and preserve the same layout and controls.

| Token | Provisional value |
|---|---|
| Background | `#000000` |
| Surface | `#1A1A1A` (solid, no blur) |
| Accent | `#FFD400` |
| Primary text | `#FFFFFF` |
| Secondary text | `#D0D0D0` |
| Composite surface | `#1A1A1A` |

All checked tokens pass 4.5:1 against both background and surface. This is the only preset approved for use without a glass fallback path.

### 4.7 Contrast results

Ratios are `token : background` and `token : composite surface`. The primary and secondary text pairs for every preset pass 4.5:1 in both contexts; the table below shows accent results and approval.

| Preset | Accent vs background | Accent vs surface | Result |
|---|---:|---:|---|
| Webby | 6.30:1 | 5.41:1 | Pass |
| Clear | 4.11:1 | 4.29:1 | UI only; not normal text |
| Midnight | 5.97:1 | 5.16:1 | Pass |
| Frost | 2.93:1 | 3.14:1 | Fail on background |
| Ember | 9.51:1 | 7.97:1 | Pass |
| Mono | 11.84:1 | 9.87:1 | Pass |
| Contrast | 14.67:1 | 12.16:1 | Pass |

These checks are token-level only. They do not guarantee contrast over arbitrary webpage imagery; the contrast scrim and fallback rules in §5 remain mandatory.

## 5. Liquid glass recipe

Glass is composed from layers, in this order:

1. **Contrast base:** a dark/light tint sufficiently opaque to support text contrast over arbitrary web content.
2. **Backdrop blur:** approximately 20–28 px, where available, with a modest saturation lift.
3. **Tint:** the theme surface token at an opacity derived from `glassIntensity` (default 0.72).
4. **Edge light:** a 1 px inner highlight on the top/leading edge plus a subtle outer border.
5. **Specular gradient:** a faint diagonal highlight at low opacity; no neon glow.
6. **Soft shadow:** low-opacity, large-radius shadow for elevation, stronger while dragging.

Reference CSS for the static gallery:

```css
.glass {
  background:
    linear-gradient(135deg, rgba(255,255,255,0.12), transparent 42%),
    var(--color-surface);
  border: 1px solid var(--color-border-subtle);
  box-shadow:
    inset 0 1px 0 var(--color-border-light),
    0 18px 48px rgba(0,0,0,0.28);
  backdrop-filter: blur(24px) saturate(1.15);
  -webkit-backdrop-filter: blur(24px) saturate(1.15);
}
```

Rules:

- Text-bearing chrome always gets a contrast base or scrim. Do not place small text directly on a highly transparent blur over unknown page content.
- The glass intensity setting adjusts blur/tint only within ranges that preserve contrast. If contrast would fail, clamp the effect.
- Do not add excessive inner glows, colored noise, or animated gradients.
- Solid fallback: when backdrop blur is unsupported, the OS reduced-transparency setting is on, or the Contrast preset is active, use an opaque or near-opaque surface that preserves the same hierarchy.
- The fallback is not an error state. It must remain attractive and clearly part of the brand.

## 6. Motion

Motion is spring-like, quick, and calm.

| Interaction | Suggested duration |
|---|---|
| Browser open / expand | 260–320 ms |
| Browser close | 180–240 ms |
| Minimize to compact pill | 220–280 ms |
| Gadget drag release / snap | 180–260 ms |
| Menu or sheet | 180–240 ms |
| Press feedback | 80–120 ms |

Rules:

- The browser expansion and host compaction should overlap into one perceived transition.
- Avoid large overshoot on browser chrome. The gadget may have a small settling motion.
- Dragging is direct manipulation; the gadget must track the finger/pointer without perceptible lag.
- Inertia may carry the gadget toward an edge, then snap.
- Motion completion is never used as timer evidence or state truth.
- Respect reduced motion: replace springs and tilt motion with short crossfades (about 100–140 ms), disable inertia, and snap immediately. Reduce or disable parallax.
- Respect reduce-transparency and high-contrast settings independently of the theme.
- Optional haptics: one light impact on snap, off by default unless the developer enables it.

## 7. Geometry and layout

- Design and test at 390 × 844 and 430 × 932 logical points, plus small and large Android devices.
- Respect safe-area insets at the top, bottom, sides, and display cutouts.
- Toolbar height is 52–60 logical units plus safe-area inset; the URL pill and every control need a minimum 44 × 44 pt iOS / 48 × 48 dp Android touch target, using hit slop where the visual is smaller.
- Glass radius is 20–28 logical units for major surfaces; controls may use smaller radii within the same family.
- The gadget is parked with 5–30% visible; default 10%. The visible portion must still provide a usable target. If 10% of the device width is smaller than the platform minimum, extend the interactive hit area inward without changing the visual resting position.
- Gadget tilt is clamped to 0–12 degrees, default 4. During a drag it may become fully visible; the webpage and browser state must not change because of the drag.
- Snapping targets are bottom-right and top-right. Do not silently invent additional corners; adding one is a product change.
- The toolbar and sheets must avoid the keyboard, safe areas, and display cutouts. The browser content should not be obscured by the parked gadget where it can be avoided.
- The menu must always offer an accessibility alternative to dragging: "Move app to other corner" and "Show app".

## 8. Typography and content density

- Use the platform system font for native chrome: SF Pro on iOS, Roboto/system sans on Android. Do not require a custom font for the MVP.
- Timer digits use tabular numerals.
- Suggested scale for review: 13 caption, 15 body, 17 emphasized/body, 22 sheet title, 28 hero title. Native implementations should map these to dynamic type rather than frozen pixel sizes.
- Avoid long blocks of chrome text. The URL pill shows the lock and domain; the overflow sheet carries secondary actions.
- Text must reflow at large accessibility sizes. Do not truncate the only label that explains a control.
- Use sentence case for actions. Avoid jargon and alarming language.

## 9. Component rules

### 9.1 Browser toolbar

- Dark or light glass surface consistent with the theme.
- Back, forward, URL pill, and overflow menu visible in expanded mode.
- Back/forward disable states are visually and semantically communicated, not just lower opacity.
- Loading progress is a thin indicator; it must not be the only loading status for screen readers.
- URL pill always visible; cannot be hidden by configuration. Shows a lock for HTTPS and the canonical domain. It must not become a misleading editable address field.
- Open-externally remains available where policy permits and is mandatory for authentication redirects.
- The toolbar can be configured less dense, but mandatory controls remain reachable.

### 9.2 Timer bar

- Optional, compact, and secondary to the page.
- Shows elapsed/required time with tabular digits.
- Accessible label updates at a sensible interval, not every second in a way that floods screen readers. Completion is announced once.
- Pauses when policy says it pauses; paused state is visible without implying failure.
- At completion, progress resolves and the completion banner appears once.

### 9.3 Overflow menu

- Bottom sheet on phones, or floating glass panel where appropriate.
- Actions: Reload, Share, Copy link, Open externally, Close.
- Unavailable actions are omitted or clearly disabled; they must not be reachable by hidden gestures.
- Include accessible host-app actions ("Move app to other corner", "Show app") so dragging is never required.
- Sheet uses modal semantics, focus containment, and a clear dismissal action.

### 9.4 Host-app gadget

- A snapshot or host-provided miniature view with a rounded, tilted silhouette.
- A grabber notch on the visible edge communicates draggability.
- Tap expands/restores the host app; drag repositions; release snaps to an allowed corner.
- While dragged, it becomes fully visible; elevation increases slightly.
- The gadget is decorative regarding page content and must not intercept webpage input except through its own surface.
- The snapshot must not leak sensitive host screens that were intentionally obscured. Capture only the approved host surface and avoid capturing secure/system overlays.

### 9.5 Compact browser pill

- The browser becomes a small edge pill; the host app returns to normal.
- Shows favicon or neutral indicator, short title/domain, timer state, and expand affordance.
- Pauses the timer when configured while minimized.
- Must be visually distinct from the host gadget.

### 9.6 Authentication sheet

Use this exact explanatory sentence:

> Sign-in opens in your secure browser.

- Provide a Continue action that starts the supported system browser or official authentication session.
- Validate the destination before launching.
- Do not mimic a provider's own sign-in UI.
- Do not offer a "stay in app" workaround.

### 9.7 Blocked screen

- Restrained shield/link icon.
- Primary copy: "This link isn't available in this app."
- A concise reason where appropriate, without exposing internal security rules.
- Go back.
- Open externally only when policy permits.
- Never render an untrusted webpage as the blocked experience.

### 9.8 Offline and error pages

- Local bundled assets; never require a network request.
- Offline title: "You're offline."
- Retry, optional open externally, current timer state, and accessible details.
- SSL, timeout, navigation failure, and blocked states use distinct, safe language.
- Do not reveal certificate internals beyond a safe summary.

### 9.9 Completion banner

- Restrained confirmation, not confetti or a reward claim beyond what the product actually validated.
- The page stays open unless the developer configured a supported action.
- Close remains available.
- Copy should say the time requirement was reached, not that attention or viewing was proven.
- Emit completion once, not on every render or appearance.

## 10. Screen reference

The Phase 1C gallery must cover:

- A: Browser open with parked gadget.
- B: Gadget being dragged.
- C: Compact browser pill with host app normal.
- D: Toolbar menu sheet.
- E: Blocked link modal.
- F: Sign-in redirect sheet.
- G: Offline page.
- H: Completion banner.
- I: Dashboard overview.
- J: Configuration editor with live preview and URL test box.
- K: Appearance preview with contrast warnings.

Each phone mockup must fit 390 × 844 and 430 × 932. Dashboard screens are desktop-first but must remain readable when narrowed.

## 11. Accessibility requirements

- Normal text: at least 4.5:1 contrast against its effective composite background. Large text and essential UI graphics: at least 3:1.
- Contrast is checked against the glass composite, including the worst realistic webpage background, not only the base token.
- Support dynamic type / font scaling where practical. Primary actions and timer state must remain legible at large sizes.
- Touch targets: 44 × 44 pt iOS, 48 × 48 dp Android, or an equivalent expanded hit area.
- Every icon-only control has a spoken label and visible focus state.
- Screen readers can operate the gadget without dragging: provide accessible actions and menu alternatives.
- Modal sheets trap focus and restore focus to the invoking control.
- Reduced motion: no inertial drag, no tilt animation, short fades, immediate snap.
- Reduced transparency: solid surfaces.
- High contrast: opaque surfaces, strong borders and focus rings, no glass blur.
- Do not use color alone to communicate state (paused, blocked, complete, error). Pair with text and iconography.
- Completion is announced once. Timer ticks do not flood assistive technology.
- No flashing content above three times per second. Progress motion must have a static equivalent.
- The URL pill must be readable by assistive tech as a destination with security context, without hiding the canonical host.

## 12. Content and tone

- Calm, direct, non-judgmental.
- Say what happened and what the user can do next.
- Never claim that a timer proves attention, reading, or watching.
- Never expose internal rule identifiers, hostnames unrelated to the request, or suspicious security diagnostics to the page.
- Do not shame or blame the user for a blocked link.
- Exact approved strings:
  - Blocked: "This link isn't available in this app."
  - Sign-in: "Sign-in opens in your secure browser."
  - Offline: "You're offline."
  - Timer completion: state that the time requirement was reached; do not claim proof.

## 13. Platform notes

- **iOS:** Use safe-area guides, handle keyboard avoidance, rotation, multiple scenes, and presentation over the correct window/scene. A snapshot can become stale; a host-provided compact view may be preferable when the host app changes rapidly.
- **Android:** Handle rotation, multi-window/split-screen, display cutouts, font scaling, TalkBack, and predictive back where appropriate. Use the host's view hierarchy without requiring overlay permission.
- **Snapshots:** capture only after layout settles, avoid capturing sensitive overlays, downscale appropriately, and release bitmaps promptly. A low-resolution still image is acceptable for the gadget; a live copy of the host UI is not assumed.
- **Dashboard:** light by default, with dark mode available. It is a working tool: restrained charts, high information density, clear tables, and no oversized decorative cards.

## 14. Open design decisions

- Token values for Midnight, Frost, Ember, Mono, and Contrast.
- Final glass blur/tint formulas per platform and GPU capability.
- Whether the gadget uses a live snapshot refresh or a single capture per session.
- Whether haptics are on by default for any interaction.
- Final icon set and logo treatment.
- Exact typography scale after device testing.
