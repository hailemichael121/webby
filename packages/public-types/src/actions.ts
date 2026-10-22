/**
 * The five routing outcomes produced by the URL policy engine.
 *
 * `block` is the most restrictive user-visible action and `in_app` is the
 * least restrictive. Platform adapters must not invent additional actions.
 */
export type WebbyRouteAction =
  | "in_app"
  | "external"
  | "system_auth"
  | "ask"
  | "block";

/**
 * Deterministic browser lifecycle states exposed by the SDK.
 *
 * `closing` is transient and `error` is terminal until the next session.
 */
export type WebbyBrowserState =
  | "idle"
  | "loading"
  | "expanded"
  | "compact"
  | "closing"
  | "error";

/** Supported resting corners for the compact Webby gadget. */
export type WebbyGadgetCorner = "top-right" | "bottom-right";

/** Runtime environment selected when the SDK is initialized. */
export type WebbyEnvironment = "development" | "production";
