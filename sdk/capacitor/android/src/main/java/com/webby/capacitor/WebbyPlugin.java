package com.webby.capacitor;

import android.view.View;
import android.view.ViewGroup;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.webby.sdk.android.AndroidWebby;
import com.webby.sdk.android.AndroidWebbyBridge;
import com.webby.sdk.android.AndroidWebbyBridgeCallbacks;
import com.webby.sdk.android.HostSnapshotHandle;
import com.webby.sdk.android.WebbyAndroidHost;
import com.webby.sdk.config.ConfigLoader;
import com.webby.sdk.config.WebbyConfigDefaults;
import com.webby.sdk.config.GadgetCorner;

import java.util.HashMap;
import java.util.Map;

/** Capacitor registration that forwards calls to the shared Android bridge. */
@CapacitorPlugin(name = "Webby")
public final class WebbyPlugin extends Plugin {
    private AndroidWebbyBridge bridge;
    private AndroidWebby webby;

    @Override
    public void load() {
        webby = new AndroidWebby(
                getContext(),
                new CapacitorHost(this),
                WebbyConfigDefaults.SAFE,
                System::currentTimeMillis
        );
        bridge = new AndroidWebbyBridge(webby);
        bridge.attachEvents(new AndroidWebbyBridgeCallbacks() {
            @Override public void success(Object value) { }
            @Override public void failure(String code, String message) { }
            @Override public void event(String name, Map<String, ?> payload) {
                JSObject event = new JSObject();
                event.put("name", name);
                JSObject eventPayload = new JSObject();
                for (Map.Entry<String, ?> entry : payload.entrySet()) {
                    eventPayload.put(entry.getKey(), entry.getValue());
                }
                event.put("payload", eventPayload);
                notifyListeners(name, event);
            }
        });
    }

    @PluginMethod
    public void init(PluginCall call) {
        Map<String, Object> args = new HashMap<>();
        args.put("appKey", call.getString("appKey", ""));
        args.put("environment", call.getString("environment", "production"));
        args.put("configJson", call.getString("configJson", null));
        dispatch("init", call, args);
    }

    @PluginMethod
    public void open(PluginCall call) {
        Map<String, Object> args = new HashMap<>();
        args.put("url", call.getString("url", ""));
        dispatch("open", call, args);
    }

    @PluginMethod
    public void close(PluginCall call) { dispatch("close", call, new HashMap<>()); }

    @PluginMethod
    public void minimize(PluginCall call) { dispatch("minimize", call, new HashMap<>()); }

    @PluginMethod
    public void expand(PluginCall call) { dispatch("expand", call, new HashMap<>()); }

    @PluginMethod
    public void setGadgetPosition(PluginCall call) {
        Map<String, Object> args = new HashMap<>();
        args.put("corner", call.getString("corner", GadgetCorner.BOTTOM_RIGHT.getWire()));
        dispatch("setGadgetPosition", call, args);
    }

    @PluginMethod
    public void isOpen(PluginCall call) { dispatch("isOpen", call, new HashMap<>()); }

    @Override
    protected void handleOnResume() {
        if (bridge != null) androidWebby().onHostResume();
    }

    @Override
    protected void handleOnPause() {
        if (bridge != null) androidWebby().onHostPause();
    }

    @Override
    protected void handleOnDestroy() {
        if (bridge != null) {
            androidWebby().onHostDestroy();
            bridge.detachEvents();
        }
    }

    private AndroidWebby androidWebby() {
        return webby;
    }

    private void dispatch(String method, PluginCall call, Map<String, Object> arguments) {
        if (bridge == null) {
            call.reject("Webby plugin is not initialized.");
            return;
        }
        bridge.call(method, arguments, new AndroidWebbyBridgeCallbacks() {
            @Override public void success(Object value) {
                JSObject result = new JSObject();
                if (value instanceof Map) {
                    for (Object entryObject : ((Map) value).entrySet()) {
                        Map.Entry entry = (Map.Entry) entryObject;
                        result.put(String.valueOf(entry.getKey()), entry.getValue());
                    }
                } else if (value instanceof Boolean) result.put("value", value);
                call.resolve(result);
            }
            @Override public void failure(String code, String message) { call.reject(message, code); }
            @Override public void event(String name, Map<String, ?> payload) { }
        });
    }

    private static final class CapacitorHost implements WebbyAndroidHost {
        private final WebbyPlugin plugin;

        private CapacitorHost(WebbyPlugin plugin) { this.plugin = plugin; }

        @Override public ViewGroup getRoot() {
            View root = plugin.getActivity().findViewById(android.R.id.content);
            if (!(root instanceof ViewGroup)) throw new IllegalStateException("Host root is unavailable.");
            return (ViewGroup) root;
        }

        @Override public HostSnapshotHandle captureHostSnapshot() { return () -> { }; }
        @Override public void restoreHost(HostSnapshotHandle snapshot) { }
        @Override public void onGadgetPositionChanged(GadgetCorner corner) { }
    }
}
