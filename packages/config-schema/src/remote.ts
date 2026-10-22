import { cloneConfig, SAFE_DEFAULT_CONFIG } from "./defaults.ts";
import type { WebbyConfig } from "./types.ts";
import {
  materializeConfig,
  validateRawConfig,
} from "./validate.ts";

/**
 * Configuration paths that remote values may never override.
 *
 * Mandatory SDK URL policy lives outside configuration entirely, but these
 * local paths are also non-negotiable once selected by the integrator.
 * Analytics enablement is handled separately by explicit host consent.
 */
export const MANDATORY_LOCAL_PATHS: readonly string[] = Object.freeze([
  "schemaVersion",
  "environment",
  "rules",
  "session.mode",
  "session.clearOnClose",
]);

/** Reason a remote leaf value was rejected. */
export type RemoteRejectionReason =
  | "mandatory"
  | "locked"
  | "consent";

/** One rejected remote configuration leaf. */
export interface RemoteRejection {
  /** Dot-separated leaf path in the configuration object. */
  readonly path: string;
  /** Why the value was rejected. */
  readonly reason: RemoteRejectionReason;
}

/** Options controlling eligible remote overrides. */
export interface RemoteOverrideOptions {
  /** Dot-separated local paths that remote configuration may not override. */
  readonly lockedPaths?: readonly string[];
  /** Explicit host consent for analytics collection. Defaults to false. */
  readonly analyticsConsent?: boolean;
}

/** Result of applying schema-valid remote overrides to a local config. */
export interface RemoteOverrideResult {
  /** Effective configuration after eligible overrides. */
  readonly config: WebbyConfig;
  /** Leaf paths successfully overridden by remote configuration. */
  readonly appliedPaths: readonly string[];
  /** Remote leaves rejected by mandatory, lock, or consent rules. */
  readonly rejectedPaths: readonly RemoteRejection[];
  /** Safe validation errors; any error rejects the entire remote payload. */
  readonly errors: readonly string[];
}

/** Source of an effective configuration leaf value. */
export type ConfigProvenance = "local" | "remote" | "default";

/** Result of resolving local configuration, fallback, and remote overrides. */
export interface ResolvedConfigResult {
  /** Fully materialized effective configuration. */
  readonly config: WebbyConfig;
  /** True when invalid local configuration forced the safe fallback. */
  readonly usedFallback: boolean;
  /** Local and remote validation errors. */
  readonly errors: readonly string[];
  /** Leaf paths overridden by remote configuration. */
  readonly appliedPaths: readonly string[];
  /** Remote leaves rejected by policy. */
  readonly rejectedPaths: readonly RemoteRejection[];
  /** Provenance for every effective leaf path. */
  readonly provenance: Readonly<Record<string, ConfigProvenance>>;
}

/**
 * Applies remote leaves that are not mandatory, locally locked, or unconsented.
 *
 * The entire remote payload is schema-validated first. An invalid payload is
 * rejected as a whole with no partial application. Mandatory URL rules,
 * schema version, environment, and session-clearing choices can never be
 * changed remotely. `analytics.enabled: true` requires explicit consent.
 */
export function applyEligibleRemoteOverrides(
  local: WebbyConfig,
  remote: unknown,
  options: RemoteOverrideOptions = {},
): RemoteOverrideResult {
  const config = cloneConfig(local);
  const raw = validateRawConfig(remote);
  if (!raw.ok || raw.value === null) {
    return {
      config,
      appliedPaths: [],
      rejectedPaths: [],
      errors: raw.errors.map((error) => `remote: ${error}`),
    };
  }

  const lockedPaths = normalizeLockedPaths(options.lockedPaths);
  const appliedPaths: string[] = [];
  const rejectedPaths: RemoteRejection[] = [];

  for (const path of collectLeafPaths(raw.value)) {
    const value = getPath(raw.value, path);

    if (
      MANDATORY_LOCAL_PATHS.some((mandatory) =>
        isAtOrUnder(path, mandatory),
      )
    ) {
      rejectedPaths.push({ path, reason: "mandatory" });
      continue;
    }

    if (lockedPaths.some((locked) => isAtOrUnder(path, locked))) {
      rejectedPaths.push({ path, reason: "locked" });
      continue;
    }

    if (
      path === "analytics.enabled" &&
      value === true &&
      options.analyticsConsent !== true
    ) {
      rejectedPaths.push({ path, reason: "consent" });
      continue;
    }

    setPath(config as unknown as Record<string, unknown>, path, value);
    appliedPaths.push(path);
  }

  return {
    config,
    appliedPaths,
    rejectedPaths,
    errors: [],
  };
}

/**
 * Resolves local configuration, safe fallback, remote overrides, and provenance.
 *
 * Invalid local configuration fails closed to `SAFE_DEFAULT_CONFIG`; eligible
 * remote appearance or timer values may still apply, but mandatory URL policy
 * remains the safe fallback. Provenance reports whether each effective leaf
 * came from local input, a remote value, or a safe schema default.
 */
export function resolveEffectiveConfig(
  localInput: unknown,
  remoteInput: unknown,
  options: RemoteOverrideOptions = {},
): ResolvedConfigResult {
  const localRaw = validateRawConfig(localInput);
  let localConfig: WebbyConfig;
  let localLeaves: readonly string[];
  let localErrors: readonly string[];
  let usedFallback: boolean;

  if (localRaw.ok && localRaw.value !== null) {
    localConfig = materializeConfig(localRaw.value);
    localLeaves = collectLeafPaths(localRaw.value);
    localErrors = [];
    usedFallback = false;
  } else {
    localConfig = cloneConfig(SAFE_DEFAULT_CONFIG);
    localLeaves = [];
    localErrors = localRaw.errors;
    usedFallback = true;
  }

  const override = applyEligibleRemoteOverrides(
    localConfig,
    remoteInput,
    options,
  );
  const applied = new Set(override.appliedPaths);
  const localSet = new Set(localLeaves);
  const provenance: Record<string, ConfigProvenance> = {};

  for (const path of collectLeafPaths(override.config)) {
    if (applied.has(path)) {
      provenance[path] = "remote";
    } else if (localSet.has(path)) {
      provenance[path] = "local";
    } else {
      provenance[path] = "default";
    }
  }

  return {
    config: override.config,
    usedFallback,
    errors: [...localErrors, ...override.errors],
    appliedPaths: override.appliedPaths,
    rejectedPaths: override.rejectedPaths,
    provenance: Object.freeze(provenance),
  };
}

function normalizeLockedPaths(
  paths: readonly string[] | undefined,
): readonly string[] {
  if (!Array.isArray(paths)) {
    return [];
  }
  const normalized: string[] = [];
  for (const path of paths) {
    if (typeof path !== "string") {
      continue;
    }
    const trimmed = path.trim().replace(/^\.+/u, "").replace(/\.+$/u, "");
    if (trimmed.length === 0) {
      continue;
    }
    const segments = trimmed.split(".");
    if (segments.some((segment) => segment.length === 0)) {
      continue;
    }
    normalized.push(trimmed);
  }
  return normalized;
}

function isAtOrUnder(path: string, root: string): boolean {
  return path === root || path.startsWith(`${root}.`);
}

function collectLeafPaths(value: unknown, prefix = ""): string[] {
  if (Array.isArray(value)) {
    return prefix.length === 0 ? [] : [prefix];
  }
  if (isJsonObject(value)) {
    const paths: string[] = [];
    for (const [key, nested] of Object.entries(value)) {
      const path = prefix.length === 0 ? key : `${prefix}.${key}`;
      paths.push(...collectLeafPaths(nested, path));
    }
    return paths;
  }
  return prefix.length === 0 ? [] : [prefix];
}

function getPath(value: Record<string, unknown>, path: string): unknown {
  let current: unknown = value;
  for (const segment of path.split(".")) {
    if (!isJsonObject(current)) {
      return undefined;
    }
    current = current[segment];
  }
  return current;
}

function setPath(
  target: Record<string, unknown>,
  path: string,
  value: unknown,
): void {
  const segments = path.split(".");
  let current = target;
  for (let index = 0; index < segments.length - 1; index += 1) {
    const segment = segments[index];
    if (segment === undefined) {
      return;
    }
    const nested = current[segment];
    if (!isJsonObject(nested)) {
      const created: Record<string, unknown> = {};
      current[segment] = created;
      current = created;
    } else {
      current = nested;
    }
  }
  const leaf = segments[segments.length - 1];
  if (leaf !== undefined) {
    current[leaf] = structuredClone(value);
  }
}

function isJsonObject(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}
