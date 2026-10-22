import { Ajv2020 } from "ajv/dist/2020.js";
import type { ErrorObject } from "ajv";

import { cloneConfig, SAFE_DEFAULT_CONFIG } from "./defaults.ts";
import { configSchema } from "./schema.ts";
import type { WebbyConfig } from "./types.ts";

/** Successful configuration validation with a fully materialized config. */
export interface ConfigValidationSuccess {
  /** Validation succeeded. */
  readonly ok: true;
  /** Validated configuration with safe defaults applied. */
  readonly config: WebbyConfig;
}

/** Failed configuration validation with safe error strings. */
export interface ConfigValidationFailure {
  /** Validation failed. */
  readonly ok: false;
  /** Safe validation messages that do not echo sensitive input. */
  readonly errors: readonly string[];
}

/** Result of validating one configuration value. */
export type ConfigValidationResult =
  | ConfigValidationSuccess
  | ConfigValidationFailure;

/** Result of parsing configuration with a fail-closed fallback. */
export interface ParseConfigResult {
  /** Effective configuration, either validated input or the safe fallback. */
  readonly config: WebbyConfig;
  /** True when the fail-closed fallback was used. */
  readonly usedFallback: boolean;
  /** Validation errors explaining why the fallback was used. */
  readonly errors: readonly string[];
}

/** Internal result of validating raw schema shape before applying defaults. */
export interface RawConfigValidation {
  /** Whether the raw value matched the schema. */
  readonly ok: boolean;
  /** Cloned raw object when validation succeeded, otherwise null. */
  readonly value: Record<string, unknown> | null;
  /** Safe validation messages. */
  readonly errors: readonly string[];
}

const ajv = new Ajv2020({
  allErrors: true,
  strict: true,
});

const validateSchema = ajv.compile(configSchema);

/**
 * Validates a configuration value and applies safe defaults.
 *
 * Never throws: malformed, non-JSON, missing, or hostile input is reported as
 * `ok: false` with safe error strings. Unknown keys are rejected because the
 * schema sets `additionalProperties: false` at every object level.
 */
export function validateConfig(input: unknown): ConfigValidationResult {
  const raw = validateRawConfig(input);
  if (!raw.ok || raw.value === null) {
    return { ok: false, errors: raw.errors };
  }
  return {
    ok: true,
    config: materializeConfig(raw.value),
  };
}

/**
 * Validates configuration or returns the fail-closed safe default.
 *
 * The fallback denies every URL (strict allowlist, empty allowlist, default
 * `block`) while retaining usable appearance and timer defaults. The returned
 * config is a fresh clone and may be held safely by the caller.
 */
export function parseConfigOrFallback(input: unknown): ParseConfigResult {
  const result = validateConfig(input);
  if (result.ok) {
    return {
      config: result.config,
      usedFallback: false,
      errors: [],
    };
  }
  return {
    config: cloneConfig(SAFE_DEFAULT_CONFIG),
    usedFallback: true,
    errors: result.errors,
  };
}

/** Validates raw configuration shape without applying defaults or mutations. */
export function validateRawConfig(input: unknown): RawConfigValidation {
  let cloned: unknown;
  try {
    cloned = structuredClone(input);
  } catch {
    return {
      ok: false,
      value: null,
      errors: ["configuration is not a cloneable JSON value"],
    };
  }

  try {
    if (!validateSchema(cloned)) {
      return {
        ok: false,
        value: null,
        errors: formatErrors(validateSchema.errors),
      };
    }
  } catch {
    return {
      ok: false,
      value: null,
      errors: ["configuration could not be validated"],
    };
  }

  if (!isJsonObject(cloned)) {
    return {
      ok: false,
      value: null,
      errors: ["/ must be an object"],
    };
  }

  return { ok: true, value: cloned, errors: [] };
}

/** Applies safe defaults to an already schema-valid raw configuration. */
export function materializeConfig(
  raw: Record<string, unknown>,
): WebbyConfig {
  const base = structuredClone(SAFE_DEFAULT_CONFIG) as unknown as Record<
    string,
    unknown
  >;
  mergeInto(base, raw);
  return base as unknown as WebbyConfig;
}

function mergeInto(
  target: Record<string, unknown>,
  source: Record<string, unknown>,
): void {
  for (const [key, value] of Object.entries(source)) {
    const existing = target[key];
    if (isJsonObject(value) && isJsonObject(existing)) {
      mergeInto(existing, value);
    } else {
      target[key] = structuredClone(value);
    }
  }
}

function formatErrors(
  errors: readonly ErrorObject[] | null | undefined,
): readonly string[] {
  if (errors === null || errors === undefined || errors.length === 0) {
    return ["configuration is invalid"];
  }
  return errors.map((error) => {
    const path = error.instancePath.length === 0 ? "/" : error.instancePath;
    const params = error.params as Record<string, unknown>;
    const property =
      typeof params.additionalProperty === "string"
        ? ` (${params.additionalProperty})`
        : "";
    return `${path}${property}: ${error.message ?? "is invalid"}`;
  });
}

function isJsonObject(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}
