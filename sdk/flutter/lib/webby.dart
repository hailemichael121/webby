import 'dart:async';
import 'dart:io' show Platform;

import 'package:flutter/services.dart';

/// Deterministic result returned by a Webby session.
class WebbyResult {
  const WebbyResult({
    required this.sessionId,
    required this.url,
    required this.secondsSpent,
    required this.secondsRequired,
    required this.completed,
    required this.leftEarly,
    required this.reason,
  });

  final String sessionId;
  final String url;
  final int secondsSpent;
  final int secondsRequired;
  final bool completed;
  final bool leftEarly;
  final String reason;

  factory WebbyResult.fromMap(Map<Object?, Object?> map) => WebbyResult(
    sessionId: map['sessionId']! as String,
    url: map['url']! as String,
    secondsSpent: map['secondsSpent']! as int,
    secondsRequired: map['secondsRequired']! as int,
    completed: map['completed']! as bool,
    leftEarly: map['leftEarly']! as bool,
    reason: map['reason']! as String,
  );
}

/// Typed event envelope. Payload fields are decoded by the named event model.
class WebbyEvent {
  const WebbyEvent(this.name, this.payload);

  final String name;
  final Map<Object?, Object?> payload;
}

/// Raised when the native Android bridge is unavailable.
class WebbyUnsupportedPlatformException implements Exception {
  const WebbyUnsupportedPlatformException();

  @override
  String toString() =>
      'Webby Android native bridge is unavailable on this platform.';
}

/// Thin Flutter platform-channel adapter; browser policy remains native.
class Webby {
  Webby({MethodChannel? channel, EventChannel? events})
    : _channel = channel ?? const MethodChannel('webby/android'),
      _events = events ?? const EventChannel('webby/android/events');

  final MethodChannel _channel;
  final EventChannel _events;

  Stream<WebbyEvent> get events {
    _requireAndroid();
    return _events.receiveBroadcastStream().map((Object? value) {
      final map = Map<Object?, Object?>.from(value! as Map);
      return WebbyEvent(
        map['name']! as String,
        Map<Object?, Object?>.from(map['payload']! as Map),
      );
    });
  }

  Future<void> init({
    required String appKey,
    String environment = 'production',
    String? configJson,
  }) {
    _requireAndroid();
    return _channel.invokeMethod<void>('init', {
      'appKey': appKey,
      'environment': environment,
      if (configJson != null) 'configJson': configJson,
    });
  }

  Future<WebbyResult> open(String url, {Map<String, Object?>? options}) async {
    _requireAndroid();
    final result = await _channel.invokeMethod<Map<Object?, Object?>>('open', {
      'url': url,
      if (options != null) 'options': options,
    });
    return WebbyResult.fromMap(result!);
  }

  Future<void> close() {
    _requireAndroid();
    return _channel.invokeMethod<void>('close');
  }

  Future<void> minimize() {
    _requireAndroid();
    return _channel.invokeMethod<void>('minimize');
  }

  Future<void> expand() {
    _requireAndroid();
    return _channel.invokeMethod<void>('expand');
  }

  Future<void> setGadgetPosition(String corner) {
    _requireAndroid();
    return _channel.invokeMethod<void>('setGadgetPosition', {'corner': corner});
  }

  Future<bool> isOpen() async {
    _requireAndroid();
    return (await _channel.invokeMethod<bool>('isOpen')) ?? false;
  }

  void _requireAndroid() {
    if (!Platform.isAndroid) throw const WebbyUnsupportedPlatformException();
  }
}
