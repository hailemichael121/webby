import React from 'react';
import ReactTestRenderer from 'react-test-renderer';
import {Text} from 'react-native';

jest.mock('react-native-webview', () => ({WebView: () => null}));
jest.mock('react-native-safe-area-context', () => {
  const React = require('react');
  return {
    SafeAreaProvider: ({children}: {children: React.ReactNode}) => children,
    useSafeAreaInsets: () => ({top: 0, right: 0, bottom: 0, left: 0}),
  };
});

import App from '../App';
import config from '../src/webby.config.json';
import {
  allows,
  blocks,
  opensExternally,
  requiresSystemAuth,
  type WebbyConfig,
} from '../src/policy';

const typedConfig = config as WebbyConfig;

test('renders the native host screen', async () => {
  let tree: ReactTestRenderer.ReactTestRenderer | undefined;
  await ReactTestRenderer.act(() => {
    tree = ReactTestRenderer.create(<App />);
  });
  expect(tree).toBeTruthy();
  expect(tree!.root.findAllByType(Text).length).toBeGreaterThan(0);
  const rendered = JSON.stringify(tree!.toJSON());
  expect(rendered).toContain('The same shop');
  expect(rendered).toContain('Open the mock store');
});

test('policy matches exact and nested hosts without suffix tricks', () => {
  expect(allows(typedConfig, new URL('https://example.com/checkout'))).toBe(true);
  expect(allows(typedConfig, new URL('https://shop.example.com/'))).toBe(true);
  expect(allows(typedConfig, new URL('https://example.com.evil.test/'))).toBe(false);
  expect(
    requiresSystemAuth(typedConfig, new URL('https://accounts.google.com/')),
  ).toBe(true);
  expect(blocks(typedConfig, new URL('javascript:alert(1)'))).toBe(true);
  expect(
    opensExternally(typedConfig, new URL('mailto:hello@example.com')),
  ).toBe(true);
});
