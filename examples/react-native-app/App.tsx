import React from 'react';
import {StatusBar} from 'react-native';
import {SafeAreaProvider} from 'react-native-safe-area-context';

import {WebbyStore} from './src/WebbyStore';
import config from './src/webby.config.json';
import type {WebbyConfig} from './src/policy';

export default function App() {
  return (
    <SafeAreaProvider>
      <StatusBar barStyle="dark-content" />
      <WebbyStore config={config as WebbyConfig} />
    </SafeAreaProvider>
  );
}
