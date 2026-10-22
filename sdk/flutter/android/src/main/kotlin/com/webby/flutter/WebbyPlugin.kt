package com.webby.flutter

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import com.webby.sdk.android.AndroidWebby
import com.webby.sdk.android.AndroidWebbyBridge
import com.webby.sdk.android.AndroidWebbyBridgeCallbacks
import com.webby.sdk.android.HostSnapshotHandle
import com.webby.sdk.android.WebbyAndroidHost
import com.webby.sdk.config.GadgetCorner
import com.webby.sdk.config.SAFE_DEFAULT_CONFIG
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel

/** Reusable Flutter registration; browser behavior remains in the Android SDK. */
class WebbyPlugin : FlutterPlugin, ActivityAware, MethodChannel.MethodCallHandler,
    EventChannel.StreamHandler {
    private var methodChannel: MethodChannel? = null
    private var eventChannel: EventChannel? = null
    private var eventSink: EventChannel.EventSink? = null
    private var bridge: AndroidWebbyBridge? = null
    private var webby: AndroidWebby? = null
    private var activity: Activity? = null

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        methodChannel = MethodChannel(binding.binaryMessenger, "webby/android").also {
            it.setMethodCallHandler(this)
        }
        eventChannel = EventChannel(binding.binaryMessenger, "webby/android/events").also {
            it.setStreamHandler(this)
        }
    }

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        val currentBridge = bridge
        if (currentBridge == null) {
            result.error("UNAVAILABLE", "Webby Android activity is unavailable.", null)
            return
        }
        val args = (call.arguments as? Map<*, *>)
            ?.entries
            ?.associate { it.key.toString() to it.value }
            ?: emptyMap()
        currentBridge.call(call.method, args, callbacks(result))
    }

    override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
        eventSink = events
        bridge?.attachEvents(callbacks())
    }

    override fun onCancel(arguments: Any?) {
        bridge?.detachEvents()
        eventSink = null
    }

    override fun onAttachedToActivity(binding: ActivityPluginBinding) {
        activity = binding.activity
        val host = object : WebbyAndroidHost {
            override val root: ViewGroup
                get() = activity?.findViewById<View>(android.R.id.content) as? ViewGroup
                    ?: error("Flutter host root is unavailable")
            override fun captureHostSnapshot(): HostSnapshotHandle = HostSnapshotHandle { }
            override fun restoreHost(snapshot: HostSnapshotHandle?) = Unit
            override fun onGadgetPositionChanged(corner: GadgetCorner) = Unit
        }
        webby = AndroidWebby(binding.activity, host, SAFE_DEFAULT_CONFIG) { System.currentTimeMillis() }
        bridge = AndroidWebbyBridge(webby!!)
        if (eventSink != null) bridge?.attachEvents(callbacks())
    }

    override fun onDetachedFromActivityForConfigChanges() = detachActivity()
    override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) =
        onAttachedToActivity(binding)
    override fun onDetachedFromActivity() = detachActivity()

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        bridge?.detachEvents()
        methodChannel?.setMethodCallHandler(null)
        eventChannel?.setStreamHandler(null)
        detachActivity()
        methodChannel = null
        eventChannel = null
    }

    private fun detachActivity() {
        webby?.onHostDestroy()
        bridge?.detachEvents()
        bridge = null
        webby = null
        activity = null
    }

    private fun callbacks(result: MethodChannel.Result? = null) = object : AndroidWebbyBridgeCallbacks {
        override fun success(value: Any?) { result?.success(value) }
        override fun failure(code: String, message: String) { result?.error(code, message, null) }
        override fun event(name: String, payload: Map<String, Any?>) {
            eventSink?.success(mapOf("name" to name, "payload" to payload))
        }
    }
}
