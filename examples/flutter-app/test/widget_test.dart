import 'package:flutter_test/flutter_test.dart';

import 'package:flutterexample/main.dart';
import 'package:flutterexample/webby_config.dart';

const config = WebbyConfig(
  appName: 'Fable & Field',
  framework: 'Flutter',
  storeAsset: 'assets/store.html',
  allowedHosts: ['example.com'],
  authHosts: ['accounts.google.com'],
  externalSchemes: ['mailto'],
  blockedSchemes: ['intent', 'javascript'],
  policyLabel: 'Strict allowlist',
);

void main() {
  testWidgets('host screen exposes the bundled store and policy', (tester) async {
    await tester.pumpWidget(const WebbyApp(config: config));

    expect(find.textContaining('The same shop'), findsOneWidget);
    expect(find.text('Open the mock store'), findsOneWidget);
    expect(find.text('example.com'), findsOneWidget);
    expect(find.text('System auth'), findsOneWidget);
    expect(find.text('Blocked'), findsOneWidget);
  });

  test('config handles exact and nested host matches', () {
    expect(config.allows(Uri.parse('https://example.com/checkout')), isTrue);
    expect(config.allows(Uri.parse('https://shop.example.com/')), isTrue);
    expect(config.allows(Uri.parse('https://example.com.evil.test/')), isFalse);
    expect(config.requiresSystemAuth(Uri.parse('https://accounts.google.com/')), isTrue);
    expect(config.blocks(Uri.parse('javascript:alert(1)')), isTrue);
    expect(config.opensExternally(Uri.parse('mailto:hello@example.com')), isTrue);
  });
}
