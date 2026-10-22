import {
  Capacitor,
  registerPlugin,
  type PluginListenerHandle,
} from "@capacitor/core";
import type {
  Webby,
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

interface NativeWebbyPlugin {
  init(options: WebbyInitOptions): Promise<void>;
  open(options: { url: string; options?: WebbyOpenOptions }): Promise<WebbyResult>;
  close(): Promise<void>;
  minimize(): Promise<void>;
  expand(): Promise<void>;
  setGadgetPosition(options: { corner: WebbyGadgetCorner }): Promise<void>;
  isOpen(): Promise<{ value: boolean }>;
  addListener<E extends WebbyEventName>(
    event: E,
    listener: WebbyEventListener<E>,
  ): Promise<PluginListenerHandle>;
}

const nativeWebby = registerPlugin<NativeWebbyPlugin>("Webby");

function ensureAndroid(): void {
  if (!Capacitor.isNativePlatform() || Capacitor.getPlatform() !== "android") {
    throw new Error("Webby Capacitor Android plugin is unavailable on this platform.");
  }
}

/** Thin Capacitor adapter; native Android owns browser and security behavior. */
export class CapacitorWebby implements Webby {
  init(options: WebbyInitOptions): Promise<void> {
    ensureAndroid();
    return nativeWebby.init(options);
  }

  open(url: string, options?: WebbyOpenOptions): Promise<WebbyResult> {
    ensureAndroid();
    return nativeWebby.open({ url, options });
  }

  close(): Promise<void> {
    ensureAndroid();
    return nativeWebby.close();
  }

  minimize(): Promise<void> {
    ensureAndroid();
    return nativeWebby.minimize();
  }

  expand(): Promise<void> {
    ensureAndroid();
    return nativeWebby.expand();
  }

  setGadgetPosition(corner: WebbyGadgetCorner): Promise<void> {
    ensureAndroid();
    return nativeWebby.setGadgetPosition({ corner });
  }

  async isOpen(): Promise<boolean> {
    ensureAndroid();
    return (await nativeWebby.isOpen()).value;
  }

  on<E extends WebbyEventName>(
    event: E,
    listener: WebbyEventListener<E>,
  ): WebbyUnsubscribe {
    let handle: PluginListenerHandle | undefined;
    let cancelled = false;
    void nativeWebby.addListener(event, listener).then(value => {
      if (cancelled) {
        void value.remove();
      } else {
        handle = value;
      }
    });
    return () => {
      cancelled = true;
      void handle?.remove();
    };
  }

  onAuthReturn(listener: WebbyAuthReturnListener): WebbyUnsubscribe {
    return this.on("auth_return", listener);
  }
}

/** Singleton convenience export matching the other adapters. */
export const Webby = new CapacitorWebby();

export type { WebbyEventMap, WebbyEventName } from "../../../packages/public-types/src/index.ts";
