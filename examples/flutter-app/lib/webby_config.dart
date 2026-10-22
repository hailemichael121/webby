import 'dart:convert';

import 'package:flutter/services.dart';

class WebbyConfig {
  const WebbyConfig({
    required this.appName,
    required this.framework,
    required this.storeAsset,
    required this.allowedHosts,
    required this.authHosts,
    required this.externalSchemes,
    required this.blockedSchemes,
    required this.policyLabel,
  });

  final String appName;
  final String framework;
  final String storeAsset;
  final List<String> allowedHosts;
  final List<String> authHosts;
  final List<String> externalSchemes;
  final List<String> blockedSchemes;
  final String policyLabel;

  static Future<WebbyConfig> load([
    String asset = 'assets/webby.config.json',
  ]) async {
    final source = await rootBundle.loadString(asset);
    final json = jsonDecode(source) as Map<String, dynamic>;
    return WebbyConfig.fromJson(json);
  }

  factory WebbyConfig.fromJson(Map<String, dynamic> json) {
    List<String> strings(String key) =>
        (json[key] as List<dynamic>? ?? const <dynamic>[])
            .cast<String>()
            .toList(growable: false);

    return WebbyConfig(
      appName: json['appName'] as String? ?? 'Fable & Field',
      framework: json['framework'] as String? ?? 'Flutter',
      storeAsset: json['storeAsset'] as String? ?? 'assets/store.html',
      allowedHosts: strings('allowedHosts'),
      authHosts: strings('authHosts'),
      externalSchemes: strings('externalSchemes'),
      blockedSchemes: strings('blockedSchemes'),
      policyLabel: json['policyLabel'] as String? ?? 'Strict allowlist',
    );
  }

  bool allows(Uri uri) => _hostMatches(uri.host, allowedHosts);

  bool requiresSystemAuth(Uri uri) => _hostMatches(uri.host, authHosts);

  bool opensExternally(Uri uri) => externalSchemes.contains(uri.scheme);

  bool blocks(Uri uri) => blockedSchemes.contains(uri.scheme);

  static bool _hostMatches(String host, List<String> hosts) {
    final normalized = host.toLowerCase();
    return hosts.any((candidate) {
      final allowed = candidate.toLowerCase();
      return normalized == allowed || normalized.endsWith('.$allowed');
    });
  }
}
