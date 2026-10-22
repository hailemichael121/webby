export type WebbyConfig = {
  appName: string;
  framework: string;
  startUrl: string;
  allowedHosts: string[];
  authHosts: string[];
  externalSchemes: string[];
  blockedSchemes: string[];
  policyLabel: string;
};

function hostMatches(host: string, candidates: string[]): boolean {
  const normalized = host.toLowerCase();
  return candidates.some(candidate => {
    const allowed = candidate.toLowerCase();
    return normalized === allowed || normalized.endsWith(`.${allowed}`);
  });
}

export function allows(config: WebbyConfig, uri: URL): boolean {
  return hostMatches(uri.hostname, config.allowedHosts);
}

export function requiresSystemAuth(config: WebbyConfig, uri: URL): boolean {
  return hostMatches(uri.hostname, config.authHosts);
}

export function opensExternally(config: WebbyConfig, uri: URL): boolean {
  return config.externalSchemes.includes(uri.protocol.replace(':', ''));
}

export function blocks(config: WebbyConfig, uri: URL): boolean {
  return config.blockedSchemes.includes(uri.protocol.replace(':', ''));
}
