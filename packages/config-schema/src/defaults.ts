import type { WebbyConfig } from "./types.ts";

/**
 * Fail-closed defaults used when local configuration is missing or invalid.
 *
 * URL rules deny everything: strict allowlisting is enabled with an empty
 * allowlist and the default action is `block`. Appearance, timer, toolbar,
 * and gadget defaults remain usable so the SDK can still initialize and show
 * an honest local error state.
 */
export const SAFE_DEFAULT_CONFIG: WebbyConfig = deepFreeze({
  schemaVersion: 1,
  environment: "production",
  rules: {
    defaultAction: "block",
    strictAllowlist: true,
    allowlist: [],
    blocklist: [],
    routingRules: [],
  },
  theme: {
    mode: "auto",
    preset: "webby",
    accent: "#8B84FF",
    cornerRadius: 24,
    glassIntensity: 0.72,
  },
  toolbar: {
    back: true,
    forward: true,
    reload: true,
    share: true,
    openExternally: true,
    close: true,
  },
  gadget: {
    preferredCorner: "bottom-right",
    visiblePortion: 0.1,
    draggable: true,
    tiltDegrees: 4,
  },
  timer: {
    mode: "active_visible",
    requiredSeconds: 10,
    pauseWhenMinimized: true,
    pauseWhenLoading: true,
  },
  session: {
    mode: "isolated",
    clearOnClose: true,
    retentionDays: 0,
  },
  analytics: {
    enabled: false,
    events: [],
  },
  errors: {
    mode: "inline",
    showErrorCode: false,
    blockedTitle: "Link blocked",
    blockedMessage: "This link cannot be opened in Webby.",
    offlineMessage: "You appear to be offline.",
    genericMessage: "This page could not be loaded.",
  },
});

/** Returns a deep, mutable clone of a validated configuration. */
export function cloneConfig(config: WebbyConfig): WebbyConfig {
  return structuredClone(config);
}

function deepFreeze<T>(value: T): T {
  if (typeof value === "object" && value !== null) {
    for (const nested of Object.values(value as Record<string, unknown>)) {
      deepFreeze(nested);
    }
    Object.freeze(value);
  }
  return value;
}
