package com.webby.reactnative;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;

import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.Promise;
import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.LifecycleEventListener;
import com.facebook.react.bridge.ReactContextBaseJavaModule;
import com.facebook.react.bridge.ReactMethod;
import com.facebook.react.bridge.ReadableMap;
import com.facebook.react.bridge.ReadableArray;
import com.facebook.react.bridge.ReadableType;
import com.facebook.react.bridge.WritableMap;
import com.facebook.react.modules.core.DeviceEventManagerModule;
import com.facebook.react.module.annotations.ReactModule;
import com.webby.sdk.android.AndroidWebby;
import com.webby.sdk.android.AndroidWebbyBridge;
import com.webby.sdk.android.AndroidWebbyBridgeCallbacks;
import com.webby.sdk.android.HostSnapshotHandle;
import com.webby.sdk.android.WebbyAndroidHost;
import com.webby.sdk.config.GadgetCorner;
import com.webby.sdk.config.WebbyConfigDefaults;

import java.util.HashMap;
import java.util.Map;

/** React Native Android module that forwards to the shared Webby dispatcher. */
@ReactModule(name = "WebbyAndroid")
public final class WebbyReactNativeModule extends ReactContextBaseJavaModule implements LifecycleEventListener {
    private final AndroidWebby androidWebby;
    private final AndroidWebbyBridge bridge;

    public WebbyReactNativeModule(ReactApplicationContext context) {
        super(context);
        Activity activity = context.getCurrentActivity();
        if (activity == null) throw new IllegalStateException("A resumed Activity is required.");
        androidWebby = new AndroidWebby(
            activity,
            new ReactHost(activity),
            WebbyConfigDefaults.SAFE,
            System::currentTimeMillis
        );
        bridge = new AndroidWebbyBridge(androidWebby);
        context.addLifecycleEventListener(this);
        bridge.attachEvents(new AndroidWebbyBridgeCallbacks() {
            @Override public void success(Object value) { }
            @Override public void failure(String code, String message) { }
            @Override public void event(String name, Map<String, ?> payload) {
                sendEvent(name, toWritableMap(payload));
            }
        });
    }

    @NonNull @Override public String getName() { return "WebbyAndroid"; }

    @ReactMethod public void init(ReadableMap options, Promise promise) { dispatch("init", options, promise); }
    @ReactMethod public void open(String url, ReadableMap options, Promise promise) {
        WritableMap args = Arguments.createMap();
        args.putString("url", url);
        if (options != null) args.putMap("options", options);
        dispatch("open", args, promise);
    }
    @ReactMethod public void close(Promise promise) { dispatch("close", null, promise); }
    @ReactMethod public void minimize(Promise promise) { dispatch("minimize", null, promise); }
    @ReactMethod public void expand(Promise promise) { dispatch("expand", null, promise); }
    @ReactMethod public void setGadgetPosition(String corner, Promise promise) {
        WritableMap args = Arguments.createMap();
        args.putString("corner", corner);
        dispatch("setGadgetPosition", args, promise);
    }
    @ReactMethod public void isOpen(Promise promise) { dispatch("isOpen", null, promise); }

    @Override public void onHostResume() { androidWebby.onHostResume(); }
    @Override public void onHostPause() { androidWebby.onHostPause(); }
    @Override public void onHostDestroy() {
        androidWebby.onHostDestroy();
        bridge.detachEvents();
    }

    private void dispatch(String method, ReadableMap readable, Promise promise) {
        Map<String, Object> args = new HashMap<>();
        if (readable != null) {
            for (String key : readable.toHashMap().keySet()) args.put(key, toJavaValue(readable, key));
        }
        bridge.call(method, args, new AndroidWebbyBridgeCallbacks() {
            @Override public void success(Object value) { promise.resolve(value); }
            @Override public void failure(String code, String message) { promise.reject(code, message); }
            @Override public void event(String name, Map<String, ?> payload) { }
        });
    }

    private static Object toJavaValue(ReadableMap map, String key) {
        ReadableType type = map.getType(key);
        switch (type) {
            case Null: return null;
            case Boolean: return map.getBoolean(key);
            case Number: return map.getDouble(key);
            case String: return map.getString(key);
            case Map: return map.getMap(key).toHashMap();
            case Array: return map.getArray(key).toArrayList();
            default: return null;
        }
    }

    private static WritableMap toWritableMap(Map<String, ?> source) {
        WritableMap result = Arguments.createMap();
        for (Map.Entry<String, ?> entry : source.entrySet()) {
            putValue(result, entry.getKey(), entry.getValue());
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static void putValue(WritableMap target, String key, Object value) {
        if (value == null) target.putNull(key);
        else if (value instanceof Boolean) target.putBoolean(key, (Boolean) value);
        else if (value instanceof Integer) target.putInt(key, (Integer) value);
        else if (value instanceof Number) target.putDouble(key, ((Number) value).doubleValue());
        else if (value instanceof String) target.putString(key, (String) value);
        else if (value instanceof Map) target.putMap(key, toWritableMap((Map<String, ?>) value));
        else target.putString(key, String.valueOf(value));
    }

    private void sendEvent(String name, WritableMap payload) {
        getReactApplicationContext().getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class).emit(name, payload);
    }

    private static final class ReactHost implements WebbyAndroidHost {
        private final Activity activity;
        private ReactHost(Activity activity) { this.activity = activity; }
        @Override public ViewGroup getRoot() {
            View root = activity.findViewById(android.R.id.content);
            if (!(root instanceof ViewGroup)) throw new IllegalStateException("Host root is unavailable.");
            return (ViewGroup) root;
        }
        @Override public HostSnapshotHandle captureHostSnapshot() { return () -> { }; }
        @Override public void restoreHost(HostSnapshotHandle snapshot) { }
        @Override public void onGadgetPositionChanged(GadgetCorner corner) { }
    }
}
