import type { WebbyRouteAction } from "@webby/public-types";
import { evaluateUrl, type PolicyConfig } from "@webby/rules-engine";

export const STORE_POLICY: PolicyConfig = {
  defaultAction: "in_app",
  strictAllowlist: true,
  allowlist: ["example.com"],
  blocklist: ["track.unknown.test"],
  routingRules: [
    {
      id: "checkout-in-app",
      action: "in_app",
      host: "example.com",
      pathPrefix: "/checkout",
    },
  ],
};

export type StoreRouteKind = "in_app" | "system_auth" | "external" | "blocked" | "ask";

export interface StoreRoute {
  readonly kind: StoreRouteKind;
  readonly url: string | null;
  readonly reason: string;
  readonly errorCode?: string;
}

const ACTION_TO_KIND: Record<WebbyRouteAction, StoreRouteKind> = {
  in_app: "in_app",
  system_auth: "system_auth",
  external: "external",
  block: "blocked",
  ask: "ask",
};

/**
 * Resolves a storefront link with the shared Webby rules engine.
 *
 * This is a mock host adapter, not the native Webby SDK. It exists to exercise
 * the real policy package from a browser app and to make handoff behavior
 * visible in the demo.
 */
export function resolveStoreLink(
  url: string,
  config: PolicyConfig = STORE_POLICY,
): StoreRoute {
  const decision = evaluateUrl(url, config);
  return {
    kind: ACTION_TO_KIND[decision.action],
    url: decision.normalizedUrl,
    reason: decision.reason,
    ...(decision.errorCode === undefined ? {} : { errorCode: decision.errorCode }),
  };
}
