jest.mock('react-native', () => ({
  NativeModules: {},
  Platform: {OS: 'ios'},
  NativeEventEmitter: class {
    addListener() {
      return {remove: jest.fn()};
    }
  },
}));

// Keep the package import runtime-only so the example's TypeScript project
// does not need to resolve React Native's peer dependency from sdk/.
// eslint-disable-next-line @typescript-eslint/no-require-imports
const {Webby} = require('../../../sdk/react-native/src/index');

test('rejects native calls on unsupported platforms', async () => {
  expect(() => Webby.init({appKey: 'test-key'})).toThrow(
    'Webby Android native module is unavailable on this platform.',
  );
  expect(() => Webby.isOpen()).toThrow(
    'Webby Android native module is unavailable on this platform.',
  );
});

test('returns an unsubscribe function for event listeners', () => {
  const unsubscribe = Webby.on('opened', jest.fn());
  expect(unsubscribe).toEqual(expect.any(Function));
  unsubscribe();
});
