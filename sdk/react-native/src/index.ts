import {
  NativeEventEmitter,
  NativeModules,
  Platform,
  type EmitterSubscription,
} from "react-native";
import type {
  Webby,
  WebbyAuthReturnEvent,
  WebbyAuthReturnListener,
  WebbyEventListener,
  WebbyEventMap,
  WebbyEventName,
  WebbyGadgetCorner,
  WebbyInitOptions,
  WebbyOpenOptions,
  WebbyResult,
  WebbyUnsubscribe,
} from "../../../packages/public-types/src/index.ts";

interface NativeWebbyModule {
  init(options: WebbyInitOptions): Promise<void>;
  open(url: string, options?: WebbyOpenOptions): Promise<WebbyResult>;
  close(): Promise<void>;
  minimize(): Promise<void>;
  expand(): Promise<void>;
  setGadgetPosition(corner: WebbyGadgetCorner): Promise<void>;
  isOpen(): Promise<boolean>;
}

const nativeWebby = NativeModules.WebbyAndroid as NativeWebbyModule | undefined;

function moduleOrThrow(): NativeWebbyModule {
  if (Platform.OS !== "android" || nativeWebby === undefined) {
    throw new Error("Webby Android native module is unavailable on this platform.");
  }
  return nativeWebby;
}

/** Thin React Native adapter; browser and security behavior remain native. */
export class ReactNativeWebby implements Webby {
  private readonly emitter = new NativeEventEmitter(
    nativeWebby as object | undefined,
  );

  init(options: WebbyInitOptions): Promise<void> {
    return moduleOrThrow().init(options);
  }

  open(url: string, options?: WebbyOpenOptions): Promise<WebbyResult> {
    return moduleOrThrow().open(url, options);
  }

  close(): Promise<void> {
    return moduleOrThrow().close();
  }

  minimize(): Promise<void> {
    return moduleOrThrow().minimize();
  }

  expand(): Promise<void> {
    return moduleOrThrow().expand();
  }

  setGadgetPosition(corner: WebbyGadgetCorner): Promise<void> {
    return moduleOrThrow().setGadgetPosition(corner);
  }

  isOpen(): Promise<boolean> {
    return moduleOrThrow().isOpen();
  }

  on<E extends WebbyEventName>(
    event: E,
    listener: WebbyEventListener<E>,
  ): WebbyUnsubscribe {
    const subscription: EmitterSubscription = this.emitter.addListener(
      event,
      listener as (payload: WebbyEventMap[E]) => void,
    );
    return () => subscription.remove();
  }

  onAuthReturn(listener: WebbyAuthReturnListener): WebbyUnsubscribe {
    return this.on("auth_return", listener);
  }
}

/** Singleton convenience export matching the other adapters. */
export const Webby = new ReactNativeWebby();

export type { WebbyEventMap, WebbyEventName } from "../../../packages/public-types/src/index.ts";
