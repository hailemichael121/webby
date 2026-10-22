import React, {useCallback, useEffect, useState} from 'react';
import {
  BackHandler,
  Linking,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import {useSafeAreaInsets} from 'react-native-safe-area-context';
import {WebView} from 'react-native-webview';
import type {ShouldStartLoadRequest} from 'react-native-webview/lib/WebViewTypes';

import {
  allows,
  blocks,
  opensExternally,
  requiresSystemAuth,
  type WebbyConfig,
} from './policy';
import {colors} from './theme';

type Props = {
  config: WebbyConfig;
};

export function WebbyStore({config}: Props) {
  const insets = useSafeAreaInsets();
  const [storeOpen, setStoreOpen] = useState(false);

  useEffect(() => {
    if (!storeOpen) {
      return;
    }
    const subscription = BackHandler.addEventListener('hardwareBackPress', () => {
      setStoreOpen(false);
      return true;
    });
    return () => subscription.remove();
  }, [storeOpen]);

  if (storeOpen) {
    return (
      <StoreView
        config={config}
        topInset={insets.top}
        bottomInset={insets.bottom}
        onClose={() => setStoreOpen(false)}
      />
    );
  }

  return (
    <View style={styles.screen}>
      <ScrollView
        contentContainerStyle={[
          styles.scroll,
          {paddingTop: insets.top + 14, paddingBottom: insets.bottom + 16},
        ]}
        showsVerticalScrollIndicator={false}>
        <Header config={config} />
        <View style={styles.heroCopy}>
          <Eyebrow />
          <Text style={styles.headline} accessibilityRole="header">
            The same shop,{'\n'}
            <Text style={styles.headlineAccent}>in a native frame.</Text>
          </Text>
          <Text style={styles.intro}>
            The mock store is bundled inside this React Native app. The config
            decides what stays in-app, what leaves for system auth, and what
            fails closed.
          </Text>
          <PolicyCard config={config} />
        </View>
        <View style={styles.spacer} />
        <Pressable
          accessibilityRole="button"
          accessibilityLabel="Open the mock store"
          onPress={() => setStoreOpen(true)}
          style={({pressed}) => [
            styles.launchButton,
            pressed && styles.launchButtonPressed,
          ]}>
          <Text style={styles.launchLabel}>Open the mock store</Text>
          <Text style={styles.launchArrow}>↗</Text>
        </Pressable>
        <Text style={styles.offlineNote}>
          Bundled offline · policy loaded from config
        </Text>
      </ScrollView>
    </View>
  );
}

function Header({config}: Props) {
  return (
    <View style={styles.header}>
      <View style={styles.brandTile}>
        <Text style={styles.brandSeal}>F&F</Text>
      </View>
      <Text style={styles.brandName}>{config.appName}</Text>
      <View style={styles.frameworkChip}>
        <Text style={styles.frameworkLabel}>
          {config.framework.toUpperCase()}
        </Text>
      </View>
    </View>
  );
}

function Eyebrow() {
  return (
    <View style={styles.eyebrowRow}>
      <View style={styles.eyebrowRule} />
      <Text style={styles.eyebrowText}>EMBEDDABLE HOST · LOCAL BUNDLE</Text>
    </View>
  );
}

function PolicyCard({config}: Props) {
  return (
    <View style={styles.policyCard}>
      <View style={styles.policyHead}>
        <Text style={styles.policyTitle}>Link policy</Text>
        <View style={styles.policyBadge}>
          <Text style={styles.policyBadgeText}>
            {config.policyLabel.toUpperCase()}
          </Text>
        </View>
      </View>
      <View style={styles.hairline} />
      <PolicyRow host="example.com" decision="In-app" color={colors.green} />
      <PolicyRow
        host="accounts.google.com"
        decision="System auth"
        color={colors.accent}
      />
      <PolicyRow
        host="intent · file · data"
        decision="Blocked"
        color={colors.red}
      />
      <View style={styles.configRow}>
        <Text style={styles.configText}>
          webby.config.json → WebbyStore
        </Text>
      </View>
    </View>
  );
}

function PolicyRow({
  host,
  decision,
  color,
}: {
  host: string;
  decision: string;
  color: string;
}) {
  return (
    <View style={styles.policyRow}>
      <View style={[styles.policyDot, {backgroundColor: color}]} />
      <Text style={styles.policyHost}>{host}</Text>
      <Text style={[styles.policyDecision, {color}]}>{decision}</Text>
    </View>
  );
}

function StoreView({
  config,
  topInset,
  bottomInset,
  onClose,
}: {
  config: WebbyConfig;
  topInset: number;
  bottomInset: number;
  onClose: () => void;
}) {
  const [notice, setNotice] = useState<string | null>(null);

  const showNotice = useCallback((message: string) => {
    setNotice(message);
    setTimeout(() => setNotice(null), 2600);
  }, []);

  const decideNavigation = useCallback(
    (request: ShouldStartLoadRequest): boolean => {
      const uri = new URL(request.url);
      if (
        uri.protocol === 'file:' ||
        uri.protocol === 'about:' ||
        uri.protocol === 'data:'
      ) {
        return true;
      }
      if (blocks(config, uri)) {
        showNotice('Blocked by local policy');
        return false;
      }
      if (requiresSystemAuth(config, uri)) {
        Linking.openURL(request.url).catch(() =>
          showNotice('No system app handled this link'),
        );
        showNotice('Opened in system auth');
        return false;
      }
      if (opensExternally(config, uri)) {
        Linking.openURL(request.url).catch(() =>
          showNotice('No system app handled this link'),
        );
        return false;
      }
      if (allows(config, uri)) {
        return true;
      }
      showNotice('Destination not in the allowlist');
      return false;
    },
    [config, showNotice],
  );

  return (
    <View style={[styles.storeScreen, {paddingTop: topInset}]}>
      <View style={styles.storeBar}>
        <Pressable
          accessibilityRole="button"
          accessibilityLabel="Back to host"
          onPress={onClose}
          style={({pressed}) => [
            styles.backButton,
            pressed && styles.backButtonPressed,
          ]}>
          <Text style={styles.backGlyph}>←</Text>
        </Pressable>
        <Text style={styles.storeTitle}>{config.appName}</Text>
        <View style={styles.localChip}>
          <View style={styles.localDot} />
          <Text style={styles.localLabel}>LOCAL</Text>
        </View>
      </View>

      <View style={styles.webviewFrame}>
        <WebView
          source={{uri: config.startUrl}}
          originWhitelist={['*']}
          scalesPageToFit={false}
          javaScriptEnabled
          domStorageEnabled
          allowFileAccess
          allowFileAccessFromFileURLs
          allowUniversalAccessFromFileURLs
          mixedContentMode="never"
          onShouldStartLoadWithRequest={decideNavigation}
          startInLoadingState
          style={styles.webview}
        />
        {notice !== null ? (
          <View style={[styles.notice, {bottom: bottomInset + 18}]}>
            <Text style={styles.noticeText}>{notice}</Text>
          </View>
        ) : null}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: colors.cream,
  },
  scroll: {
    flexGrow: 1,
    paddingHorizontal: 22,
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
  },
  brandTile: {
    width: 38,
    height: 38,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 11,
    backgroundColor: colors.ink,
  },
  brandSeal: {
    color: '#FFFFFF',
    fontSize: 10.5,
    fontWeight: '800',
    letterSpacing: 0.5,
  },
  brandName: {
    marginLeft: 11,
    color: colors.ink,
    fontSize: 17,
    fontWeight: '700',
    letterSpacing: -0.3,
  },
  frameworkChip: {
    marginLeft: 'auto',
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderWidth: 1,
    borderColor: colors.line,
    borderRadius: 99,
    backgroundColor: 'rgba(255,255,255,0.5)',
  },
  frameworkLabel: {
    color: colors.muted,
    fontSize: 9,
    fontWeight: '800',
    letterSpacing: 1.1,
  },
  heroCopy: {
    marginTop: 56,
  },
  eyebrowRow: {
    flexDirection: 'row',
    alignItems: 'center',
  },
  eyebrowRule: {
    width: 28,
    height: 1,
    marginRight: 9,
    backgroundColor: colors.accent,
  },
  eyebrowText: {
    color: colors.muted,
    fontSize: 9.5,
    fontWeight: '800',
    letterSpacing: 1.2,
  },
  headline: {
    marginTop: 17,
    color: colors.ink,
    fontSize: 44,
    lineHeight: 43,
    fontWeight: '800',
    letterSpacing: -2.1,
  },
  headlineAccent: {
    color: colors.accent,
  },
  intro: {
    marginTop: 20,
    color: colors.muted,
    fontSize: 14.5,
    lineHeight: 22.5,
  },
  policyCard: {
    marginTop: 28,
    borderWidth: 1,
    borderColor: colors.line,
    borderRadius: 22,
    backgroundColor: colors.surface,
    shadowColor: colors.ink,
    shadowOpacity: 0.04,
    shadowRadius: 22,
    shadowOffset: {width: 0, height: 8},
    elevation: 1,
  },
  policyHead: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 18,
    paddingTop: 15,
    paddingBottom: 13,
  },
  policyTitle: {
    color: colors.ink,
    fontSize: 13,
    fontWeight: '700',
  },
  policyBadge: {
    marginLeft: 'auto',
    paddingHorizontal: 8,
    paddingVertical: 4,
    borderRadius: 99,
    backgroundColor: colors.lavender,
  },
  policyBadgeText: {
    color: colors.accent,
    fontSize: 8.5,
    fontWeight: '800',
    letterSpacing: 0.8,
  },
  hairline: {
    height: 1,
    backgroundColor: colors.line,
  },
  policyRow: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 18,
    paddingVertical: 10,
  },
  policyDot: {
    width: 7,
    height: 7,
    borderRadius: 99,
    marginRight: 10,
  },
  policyHost: {
    color: colors.body,
    fontSize: 11.5,
    fontWeight: '600',
  },
  policyDecision: {
    marginLeft: 'auto',
    fontSize: 11,
    fontWeight: '700',
  },
  configRow: {
    paddingHorizontal: 18,
    paddingTop: 12,
    paddingBottom: 13,
    borderTopWidth: 1,
    borderTopColor: colors.line,
  },
  configText: {
    color: colors.dim,
    fontSize: 10.5,
    fontFamily: 'monospace',
  },
  spacer: {
    flex: 1,
    minHeight: 34,
  },
  launchButton: {
    height: 56,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 18,
    backgroundColor: colors.ink,
  },
  launchButtonPressed: {
    opacity: 0.86,
  },
  launchLabel: {
    color: '#FFFFFF',
    fontSize: 14.5,
    fontWeight: '700',
  },
  launchArrow: {
    marginLeft: 9,
    color: '#FFFFFF',
    fontSize: 18,
    fontWeight: '600',
  },
  offlineNote: {
    marginTop: 13,
    color: colors.muted,
    fontSize: 11.5,
    textAlign: 'center',
  },
  storeScreen: {
    flex: 1,
    backgroundColor: colors.cream,
  },
  storeBar: {
    height: 62,
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 14,
  },
  backButton: {
    width: 40,
    height: 40,
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 1,
    borderColor: colors.line,
    borderRadius: 99,
    backgroundColor: 'rgba(255,255,255,0.6)',
  },
  backButtonPressed: {
    opacity: 0.7,
  },
  backGlyph: {
    color: colors.ink,
    fontSize: 20,
    lineHeight: 22,
  },
  storeTitle: {
    marginLeft: 11,
    color: colors.ink,
    fontSize: 14.5,
    fontWeight: '700',
  },
  localChip: {
    marginLeft: 'auto',
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 9,
    paddingVertical: 6,
    borderWidth: 1,
    borderColor: colors.line,
    borderRadius: 99,
    backgroundColor: 'rgba(255,255,255,0.5)',
  },
  localDot: {
    width: 6,
    height: 6,
    marginRight: 6,
    borderRadius: 99,
    backgroundColor: colors.green,
  },
  localLabel: {
    color: colors.muted,
    fontSize: 8.5,
    fontWeight: '800',
    letterSpacing: 0.9,
  },
  webviewFrame: {
    flex: 1,
    overflow: 'hidden',
    borderTopLeftRadius: 22,
    borderTopRightRadius: 22,
    backgroundColor: colors.surface,
  },
  webview: {
    flex: 1,
    backgroundColor: colors.surface,
  },
  notice: {
    position: 'absolute',
    left: 24,
    right: 24,
    alignItems: 'center',
    paddingHorizontal: 16,
    paddingVertical: 11,
    borderRadius: 14,
    backgroundColor: colors.ink,
  },
  noticeText: {
    color: '#FFFFFF',
    fontSize: 12,
    fontWeight: '600',
  },
});
