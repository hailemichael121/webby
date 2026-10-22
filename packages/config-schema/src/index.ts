export { CONFIG_SCHEMA_VERSION, configSchema } from "./schema.ts";

export {
  cloneConfig,
  SAFE_DEFAULT_CONFIG,
} from "./defaults.ts";

export {
  parseConfigOrFallback,
  validateConfig,
} from "./validate.ts";
export type {
  ConfigValidationFailure,
  ConfigValidationResult,
  ConfigValidationSuccess,
  ParseConfigResult,
} from "./validate.ts";

export {
  applyEligibleRemoteOverrides,
  MANDATORY_LOCAL_PATHS,
  resolveEffectiveConfig,
} from "./remote.ts";
export type {
  ConfigProvenance,
  RemoteOverrideOptions,
  RemoteOverrideResult,
  RemoteRejection,
  RemoteRejectionReason,
  ResolvedConfigResult,
} from "./remote.ts";

export type {
  WebbyAnalyticsConfig,
  WebbyAnalyticsEvent,
  WebbyConfig,
  WebbyConfigRoutingRule,
  WebbyErrorDisplayMode,
  WebbyErrorsConfig,
  WebbyGadgetConfig,
  WebbyRulesConfig,
  WebbySessionConfig,
  WebbySessionMode,
  WebbyThemeConfig,
  WebbyThemeMode,
  WebbyThemePreset,
  WebbyTimerConfig,
  WebbyTimerMode,
  WebbyToolbarConfig,
} from "./types.ts";
