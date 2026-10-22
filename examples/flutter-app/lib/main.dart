import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'webby_config.dart';
import 'webby_store.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
  SystemChrome.setSystemUIOverlayStyle(
    const SystemUiOverlayStyle(
      statusBarColor: Colors.transparent,
      statusBarIconBrightness: Brightness.dark,
      statusBarBrightness: Brightness.light,
      systemNavigationBarColor: WebbyColors.cream,
      systemNavigationBarIconBrightness: Brightness.dark,
    ),
  );

  final config = await WebbyConfig.load();
  runApp(WebbyApp(config: config));
}

class WebbyApp extends StatelessWidget {
  const WebbyApp({super.key, required this.config});

  final WebbyConfig config;

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: config.appName,
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        useMaterial3: true,
        brightness: Brightness.light,
        scaffoldBackgroundColor: WebbyColors.cream,
        colorScheme: ColorScheme.fromSeed(
          seedColor: WebbyColors.accent,
          brightness: Brightness.light,
          surface: WebbyColors.surface,
        ),
        textTheme: ThemeData.light().textTheme.apply(
          bodyColor: WebbyColors.ink,
          displayColor: WebbyColors.ink,
        ),
      ),
      home: WebbyStore(config: config),
    );
  }
}
