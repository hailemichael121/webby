import 'package:flutter_test/flutter_test.dart';
import 'package:webby/webby.dart';

void main() {
  test('decodes a deterministic session result', () {
    final result = WebbyResult.fromMap({
      'sessionId': 'session-1',
      'url': 'https://example.com/',
      'secondsSpent': 12,
      'secondsRequired': 10,
      'completed': true,
      'leftEarly': false,
      'reason': 'completed',
    });

    expect(result.sessionId, 'session-1');
    expect(result.secondsSpent, 12);
    expect(result.completed, isTrue);
    expect(result.reason, 'completed');
  });

  test('fails explicitly when the Android bridge is unavailable', () async {
    final webby = Webby();
    expect(
      () => webby.init(appKey: 'test-key'),
      throwsA(isA<WebbyUnsupportedPlatformException>()),
    );
    expect(
      () => webby.events,
      throwsA(isA<WebbyUnsupportedPlatformException>()),
    );
  });
}
