import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:url_launcher/url_launcher.dart';
import 'package:webview_flutter/webview_flutter.dart';
import 'package:webview_flutter_android/webview_flutter_android.dart';

import 'webby_config.dart';

abstract final class WebbyColors {
  static const cream = Color(0xFFF5F2EB);
  static const surface = Color(0xFFFFFDF8);
  static const ink = Color(0xFF06132F);
  static const accent = Color(0xFF5B55E8);
  static const muted = Color(0xFF667087);
  static const line = Color(0xFFE2DED5);
  static const green = Color(0xFF2F8A66);
  static const red = Color(0xFFC14F5C);
  static const lavender = Color(0xFFEFEDFF);
}

class WebbyStore extends StatelessWidget {
  const WebbyStore({super.key, required this.config});

  final WebbyConfig config;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        bottom: false,
        child: LayoutBuilder(
          builder: (context, constraints) {
            return SingleChildScrollView(
              padding: const EdgeInsets.fromLTRB(22, 14, 22, 28),
              child: Center(
                child: ConstrainedBox(
                  constraints: BoxConstraints(
                    maxWidth: 560,
                    minHeight: constraints.maxHeight - 42,
                  ),
                  child: IntrinsicHeight(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        _Header(config: config),
                        const SizedBox(height: 58),
                        const _Eyebrow(),
                        const SizedBox(height: 18),
                        const _Headline(),
                        const SizedBox(height: 20),
                        const _Intro(),
                        const SizedBox(height: 30),
                        _PolicyCard(config: config),
                        const Spacer(),
                        const SizedBox(height: 30),
                        _LaunchButton(
                          onPressed: () => _openStore(context),
                        ),
                        const SizedBox(height: 13),
                        const Center(
                          child: Text(
                            'Bundled offline · policy loaded from config',
                            style: TextStyle(
                              color: WebbyColors.muted,
                              fontSize: 11.5,
                              letterSpacing: 0.1,
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            );
          },
        ),
      ),
    );
  }

  void _openStore(BuildContext context) {
    Navigator.of(context).push(
      PageRouteBuilder<void>(
        pageBuilder: (context, animation, secondaryAnimation) =>
            _StoreView(config: config),
        transitionDuration: const Duration(milliseconds: 180),
        reverseTransitionDuration: const Duration(milliseconds: 140),
        transitionsBuilder: (context, animation, secondaryAnimation, child) {
          return FadeTransition(opacity: animation, child: child);
        },
      ),
    );
  }
}

class _Header extends StatelessWidget {
  const _Header({required this.config});

  final WebbyConfig config;

  @override
  Widget build(BuildContext context) {
    return Row(
      children: [
        Container(
          width: 38,
          height: 38,
          alignment: Alignment.center,
          decoration: BoxDecoration(
            color: WebbyColors.ink,
            borderRadius: BorderRadius.circular(11),
          ),
          child: const Text(
            'F&F',
            style: TextStyle(
              color: Colors.white,
              fontSize: 10.5,
              fontWeight: FontWeight.w800,
              letterSpacing: 0.5,
            ),
          ),
        ),
        const SizedBox(width: 11),
        Text(
          config.appName,
          style: const TextStyle(
            color: WebbyColors.ink,
            fontSize: 17,
            fontWeight: FontWeight.w700,
            letterSpacing: -0.3,
          ),
        ),
        const Spacer(),
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
          decoration: BoxDecoration(
            border: Border.all(color: WebbyColors.line),
            borderRadius: BorderRadius.circular(99),
            color: Colors.white.withValues(alpha: 0.5),
          ),
          child: Text(
            config.framework.toUpperCase(),
            style: const TextStyle(
              color: WebbyColors.muted,
              fontSize: 9,
              fontWeight: FontWeight.w800,
              letterSpacing: 1.2,
            ),
          ),
        ),
      ],
    );
  }
}

class _Eyebrow extends StatelessWidget {
  const _Eyebrow();

  @override
  Widget build(BuildContext context) {
    return const Row(
      children: [
        SizedBox(
          width: 28,
          child: Divider(
            color: WebbyColors.accent,
            thickness: 1,
            height: 1,
          ),
        ),
        SizedBox(width: 9),
        Text(
          'EMBEDDABLE HOST · LOCAL BUNDLE',
          style: TextStyle(
            color: WebbyColors.muted,
            fontSize: 9.5,
            fontWeight: FontWeight.w800,
            letterSpacing: 1.25,
          ),
        ),
      ],
    );
  }
}

class _Headline extends StatelessWidget {
  const _Headline();

  @override
  Widget build(BuildContext context) {
    return const Text.rich(
      TextSpan(
        style: TextStyle(
          color: WebbyColors.ink,
          fontSize: 46,
          height: 0.98,
          fontWeight: FontWeight.w800,
          letterSpacing: -2.2,
        ),
        children: [
          TextSpan(text: 'The same shop,\n'),
          TextSpan(
            text: 'in a native frame.',
            style: TextStyle(color: WebbyColors.accent),
          ),
        ],
      ),
    );
  }
}

class _Intro extends StatelessWidget {
  const _Intro();

  @override
  Widget build(BuildContext context) {
    return const Text(
      'The mock store is bundled inside this Flutter app. One store widget '
      'opens it; the config decides what stays in-app, what leaves for system '
      'auth, and what fails closed.',
      style: TextStyle(
        color: WebbyColors.muted,
        fontSize: 14.5,
        height: 1.55,
        letterSpacing: 0.05,
      ),
    );
  }
}

class _PolicyCard extends StatelessWidget {
  const _PolicyCard({required this.config});

  final WebbyConfig config;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      decoration: BoxDecoration(
        color: WebbyColors.surface,
        border: Border.all(color: WebbyColors.line),
        borderRadius: BorderRadius.circular(22),
        boxShadow: const [
          BoxShadow(
            color: Color(0x0A06132F),
            blurRadius: 24,
            offset: Offset(0, 8),
          ),
        ],
      ),
      child: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(18, 15, 14, 13),
            child: Row(
              children: [
                const Text(
                  'Link policy',
                  style: TextStyle(
                    color: WebbyColors.ink,
                    fontSize: 13,
                    fontWeight: FontWeight.w700,
                  ),
                ),
                const Spacer(),
                Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 8,
                    vertical: 4,
                  ),
                  decoration: BoxDecoration(
                    color: WebbyColors.lavender,
                    borderRadius: BorderRadius.circular(99),
                  ),
                  child: Text(
                    config.policyLabel.toUpperCase(),
                    style: const TextStyle(
                      color: WebbyColors.accent,
                      fontSize: 8.5,
                      fontWeight: FontWeight.w800,
                      letterSpacing: 0.8,
                    ),
                  ),
                ),
              ],
            ),
          ),
          const Divider(height: 1, color: WebbyColors.line),
          _PolicyRow(
            host: 'example.com',
            decision: 'In-app',
            color: WebbyColors.green,
          ),
          _PolicyRow(
            host: 'accounts.google.com',
            decision: 'System auth',
            color: WebbyColors.accent,
          ),
          const _PolicyRow(
            host: 'intent · file · data',
            decision: 'Blocked',
            color: WebbyColors.red,
          ),
          Container(
            width: double.infinity,
            padding: const EdgeInsets.fromLTRB(18, 12, 18, 13),
            decoration: const BoxDecoration(
              border: Border(top: BorderSide(color: WebbyColors.line)),
            ),
            child: const Text(
              'webby.config.json → WebbyStore',
              style: TextStyle(
                color: Color(0xFF7C8599),
                fontSize: 10.5,
                fontFamily: 'monospace',
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _PolicyRow extends StatelessWidget {
  const _PolicyRow({
    required this.host,
    required this.decision,
    required this.color,
  });

  final String host;
  final String decision;
  final Color color;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 10),
      child: Row(
        children: [
          Container(
            width: 7,
            height: 7,
            decoration: BoxDecoration(color: color, shape: BoxShape.circle),
          ),
          const SizedBox(width: 10),
          Text(
            host,
            style: const TextStyle(
              color: Color(0xFF3F4A61),
              fontSize: 11.5,
              fontWeight: FontWeight.w600,
            ),
          ),
          const Spacer(),
          Text(
            decision,
            style: TextStyle(
              color: color,
              fontSize: 11,
              fontWeight: FontWeight.w700,
            ),
          ),
        ],
      ),
    );
  }
}

class _LaunchButton extends StatelessWidget {
  const _LaunchButton({required this.onPressed});

  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: double.infinity,
      height: 56,
      child: FilledButton(
        onPressed: onPressed,
        style: FilledButton.styleFrom(
          backgroundColor: WebbyColors.ink,
          foregroundColor: Colors.white,
          elevation: 0,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(18),
          ),
        ),
        child: const Row(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Text(
              'Open the mock store',
              style: TextStyle(fontSize: 14.5, fontWeight: FontWeight.w700),
            ),
            SizedBox(width: 9),
            Icon(Icons.arrow_outward_rounded, size: 17),
          ],
        ),
      ),
    );
  }
}

class _StoreView extends StatefulWidget {
  const _StoreView({required this.config});

  final WebbyConfig config;

  @override
  State<_StoreView> createState() => _StoreViewState();
}

class _StoreViewState extends State<_StoreView> {
  late final WebViewController _controller;
  String? _error;

  @override
  void initState() {
    super.initState();
    _controller = WebViewController()
      ..setJavaScriptMode(JavaScriptMode.unrestricted)
      ..setBackgroundColor(WebbyColors.cream)
      ..setNavigationDelegate(
        NavigationDelegate(
          onNavigationRequest: _decideNavigation,
          onWebResourceError: (error) {
            if (error.isForMainFrame ?? false) {
              setState(() => _error = error.description);
            }
          },
        ),
      )
      ..loadFlutterAsset(widget.config.storeAsset);
  }

  Future<NavigationDecision> _decideNavigation(
    NavigationRequest request,
  ) async {
    final uri = Uri.tryParse(request.url);
    if (uri == null) return NavigationDecision.prevent;
    if (!request.isMainFrame) return NavigationDecision.navigate;
    if (uri.scheme == 'about' || uri.scheme == 'data' || uri.scheme == 'file') {
      return NavigationDecision.navigate;
    }
    if (widget.config.blocks(uri)) {
      _notify('Blocked by local policy');
      return NavigationDecision.prevent;
    }
    if (widget.config.requiresSystemAuth(uri)) {
      await _launch(uri);
      _notify('Opened in system auth');
      return NavigationDecision.prevent;
    }
    if (widget.config.opensExternally(uri)) {
      await _launch(uri);
      return NavigationDecision.prevent;
    }
    if (widget.config.allows(uri)) {
      return NavigationDecision.navigate;
    }
    _notify('Destination not in the allowlist');
    return NavigationDecision.prevent;
  }

  Future<void> _launch(Uri uri) async {
    final opened = await launchUrl(uri, mode: LaunchMode.externalApplication);
    if (!opened && mounted) {
      _notify('No system app handled this link');
    }
  }

  void _notify(String message) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          content: Text(message),
          behavior: SnackBarBehavior.floating,
          backgroundColor: WebbyColors.ink,
        ),
      );
  }

  @override
  Widget build(BuildContext context) {
    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: const SystemUiOverlayStyle(
        statusBarColor: Colors.transparent,
        statusBarIconBrightness: Brightness.dark,
        systemNavigationBarColor: WebbyColors.cream,
        systemNavigationBarIconBrightness: Brightness.dark,
      ),
      child: Scaffold(
        body: SafeArea(
          child: Column(
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(14, 10, 16, 12),
                child: Row(
                  children: [
                    IconButton(
                      onPressed: () => Navigator.of(context).pop(),
                      tooltip: 'Back to host',
                      style: IconButton.styleFrom(
                        backgroundColor: Colors.white.withValues(alpha: 0.6),
                        side: const BorderSide(color: WebbyColors.line),
                        minimumSize: const Size(40, 40),
                      ),
                      icon: const Icon(
                        Icons.arrow_back_rounded,
                        size: 19,
                        color: WebbyColors.ink,
                      ),
                    ),
                    const SizedBox(width: 10),
                    const Text(
                      'Fable & Field',
                      style: TextStyle(
                        color: WebbyColors.ink,
                        fontSize: 14.5,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                    const Spacer(),
                    const _LiveBadge(),
                  ],
                ),
              ),
              Expanded(
                child: ClipRRect(
                  borderRadius: const BorderRadius.vertical(
                    top: Radius.circular(22),
                  ),
                  child: DecoratedBox(
                    decoration: const BoxDecoration(color: WebbyColors.surface),
                    child: _error == null
                        ? WebViewWidget.fromPlatformCreationParams(
                            params: AndroidWebViewWidgetCreationParams(
                              controller: _controller.platform,
                              displayWithHybridComposition: true,
                            ),
                          )
                        : _WebViewError(message: _error!),
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _LiveBadge extends StatelessWidget {
  const _LiveBadge();

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 6),
      decoration: BoxDecoration(
        border: Border.all(color: WebbyColors.line),
        borderRadius: BorderRadius.circular(99),
        color: Colors.white.withValues(alpha: 0.5),
      ),
      child: const Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          DecoratedBox(
            decoration: BoxDecoration(
              color: WebbyColors.green,
              shape: BoxShape.circle,
            ),
            child: SizedBox(width: 6, height: 6),
          ),
          SizedBox(width: 6),
          Text(
            'LOCAL',
            style: TextStyle(
              color: WebbyColors.muted,
              fontSize: 8.5,
              fontWeight: FontWeight.w800,
              letterSpacing: 0.9,
            ),
          ),
        ],
      ),
    );
  }
}

class _WebViewError extends StatelessWidget {
  const _WebViewError({required this.message});

  final String message;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(28),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(
              Icons.error_outline_rounded,
              color: WebbyColors.red,
              size: 30,
            ),
            const SizedBox(height: 12),
            const Text(
              'The local store could not load.',
              style: TextStyle(
                color: WebbyColors.ink,
                fontSize: 16,
                fontWeight: FontWeight.w700,
              ),
            ),
            const SizedBox(height: 7),
            Text(
              message,
              textAlign: TextAlign.center,
              style: const TextStyle(
                color: WebbyColors.muted,
                fontSize: 12,
                height: 1.5,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
