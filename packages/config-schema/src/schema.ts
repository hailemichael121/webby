/** Schema version implemented by this package. */
export const CONFIG_SCHEMA_VERSION = 1;

const HOST_PATTERN =
  "^(?:\\*\\.)?[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*\\.?$";

const PATH_PREFIX_PATTERN = "^/[^\\u0000-\\u001f\\u007f]*$";

/**
 * JSON Schema draft 2020-12 for Webby `schemaVersion` 1 configuration.
 *
 * All object levels set `additionalProperties: false`. Validation is
 * intentionally strict: unknown security-sensitive keys, malformed host
 * patterns, invalid enums, and out-of-range values are rejected rather than
 * silently ignored.
 */
export const configSchema = {
  $schema: "https://json-schema.org/draft/2020-12/schema",
  $id: "https://webby.dev/schemas/config-v1.json",
  title: "Webby configuration",
  description:
    "Version 1 Webby SDK configuration. Validation does not grant permissions; mandatory SDK policy is separate and cannot be overridden.",
  type: "object",
  additionalProperties: false,
  required: ["schemaVersion"],
  properties: {
    schemaVersion: {
      const: 1,
      description: "Configuration schema version.",
    },
    environment: {
      enum: ["development", "production"],
      description: "Runtime environment for this configuration.",
    },
    rules: { $ref: "#/$defs/rules" },
    theme: { $ref: "#/$defs/theme" },
    toolbar: { $ref: "#/$defs/toolbar" },
    gadget: { $ref: "#/$defs/gadget" },
    timer: { $ref: "#/$defs/timer" },
    session: { $ref: "#/$defs/session" },
    analytics: { $ref: "#/$defs/analytics" },
    errors: { $ref: "#/$defs/errors" },
  },
  $defs: {
    action: {
      enum: ["in_app", "external", "system_auth", "ask", "block"],
      description: "Route action from the shared URL policy contract.",
    },
    hostPattern: {
      type: "string",
      minLength: 1,
      maxLength: 253,
      pattern: HOST_PATTERN,
      description:
        "Exact host or explicit *.subdomain wildcard. Schemes, userinfo, ports, paths, and query strings are rejected.",
    },
    routingRule: {
      type: "object",
      additionalProperties: false,
      required: ["host", "action"],
      properties: {
        id: {
          type: "string",
          minLength: 1,
          maxLength: 64,
          pattern: "^[A-Za-z0-9._-]+$",
          description: "Stable rule identifier.",
        },
        host: { $ref: "#/$defs/hostPattern" },
        includeSubdomains: {
          type: "boolean",
          description: "Match the bare host and all subdomains.",
        },
        pathPrefix: {
          type: "string",
          minLength: 1,
          maxLength: 2048,
          pattern: PATH_PREFIX_PATTERN,
          description: "Segment-aware path prefix beginning with /.",
        },
        action: { $ref: "#/$defs/action" },
      },
    },
    rules: {
      type: "object",
      additionalProperties: false,
      properties: {
        defaultAction: { $ref: "#/$defs/action" },
        strictAllowlist: { type: "boolean" },
        allowlist: {
          type: "array",
          maxItems: 500,
          uniqueItems: true,
          items: { $ref: "#/$defs/hostPattern" },
        },
        blocklist: {
          type: "array",
          maxItems: 500,
          uniqueItems: true,
          items: { $ref: "#/$defs/hostPattern" },
        },
        routingRules: {
          type: "array",
          maxItems: 500,
          items: { $ref: "#/$defs/routingRule" },
        },
      },
    },
    theme: {
      type: "object",
      additionalProperties: false,
      properties: {
        mode: { enum: ["light", "dark", "auto"] },
        preset: {
          enum: ["webby", "clear", "midnight", "ember", "mono", "contrast"],
        },
        accent: {
          type: "string",
          pattern: "^#[0-9A-Fa-f]{6}$",
        },
        cornerRadius: {
          type: "number",
          minimum: 0,
          maximum: 48,
        },
        glassIntensity: {
          type: "number",
          minimum: 0,
          maximum: 1,
        },
      },
    },
    toolbar: {
      type: "object",
      additionalProperties: false,
      properties: {
        back: { type: "boolean" },
        forward: { type: "boolean" },
        reload: { type: "boolean" },
        share: { type: "boolean" },
        openExternally: { type: "boolean" },
        close: { type: "boolean" },
      },
    },
    gadget: {
      type: "object",
      additionalProperties: false,
      properties: {
        preferredCorner: {
          enum: ["top-right", "bottom-right"],
        },
        visiblePortion: {
          type: "number",
          minimum: 0.05,
          maximum: 0.3,
        },
        draggable: { type: "boolean" },
        tiltDegrees: {
          type: "number",
          minimum: 0,
          maximum: 12,
        },
      },
    },
    timer: {
      type: "object",
      additionalProperties: false,
      properties: {
        mode: { enum: ["visible_time", "active_visible"] },
        requiredSeconds: {
          type: "integer",
          minimum: 0,
          maximum: 86400,
        },
        pauseWhenMinimized: { type: "boolean" },
        pauseWhenLoading: { type: "boolean" },
      },
    },
    session: {
      type: "object",
      additionalProperties: false,
      properties: {
        mode: { enum: ["isolated", "persistent", "per_domain"] },
        clearOnClose: { type: "boolean" },
        retentionDays: {
          type: "integer",
          minimum: 0,
          maximum: 3650,
        },
      },
    },
    analytics: {
      type: "object",
      additionalProperties: false,
      properties: {
        enabled: { type: "boolean" },
        events: {
          type: "array",
          maxItems: 12,
          uniqueItems: true,
          items: {
            enum: [
              "link_opened",
              "link_blocked",
              "link_sent_external",
              "page_loaded",
              "time_on_link",
              "bounce",
              "timer_completed",
              "timer_abandoned",
              "browser_minimized",
              "browser_expanded",
              "browser_closed",
              "error_shown",
            ],
          },
        },
      },
    },
    errors: {
      type: "object",
      additionalProperties: false,
      properties: {
        mode: { enum: ["inline", "system"] },
        showErrorCode: { type: "boolean" },
        blockedTitle: {
          type: "string",
          minLength: 1,
          maxLength: 80,
        },
        blockedMessage: {
          type: "string",
          minLength: 1,
          maxLength: 280,
        },
        offlineMessage: {
          type: "string",
          minLength: 1,
          maxLength: 280,
        },
        genericMessage: {
          type: "string",
          minLength: 1,
          maxLength: 280,
        },
      },
    },
  },
} as const;
