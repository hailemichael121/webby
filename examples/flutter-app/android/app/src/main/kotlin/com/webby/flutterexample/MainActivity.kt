package com.webby.flutterexample

import android.view.View
import android.view.ViewGroup
import com.webby.sdk.android.AndroidWebby
import com.webby.sdk.android.AndroidWebbyBridge
import com.webby.sdk.android.AndroidWebbyBridgeCallbacks
import com.webby.sdk.android.HostSnapshotHandle
import com.webby.sdk.android.WebbyAndroidHost
import com.webby.sdk.config.GadgetCorner
import com.webby.sdk.config.SAFE_DEFAULT_CONFIG
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel

/** Flutter registration that forwards platform calls to the shared Android SDK. */
class MainActivity : FlutterActivity() {
    private lateinit var bridge: AndroidWebbyBridge
    private lateinit var androidWebby: AndroidWebby
    private var eventSink: EventChannel.EventSink? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val host = object : WebbyAndroidHost {
            override val root: ViewGroup
                get() {
                    val view = findViewById<View>(android.R.id.content)
                    return view as? ViewGroup
                        ?: error("Flutter host root is unavailable")
                }

            override fun captureHostSnapshot(): HostSnapshotHandle = HostSnapshotHandle { }
            override fun restoreHost(snapshot: HostSnapshotHandle?) = Unit
            override fun onGadgetPositionChanged(corner: GadgetCorner) = Unit
        }
        androidWebby = AndroidWebby(this, host, SAFE_DEFAULT_CONFIG) { System.currentTimeMillis() }
        bridge = AndroidWebbyBridge(androidWebby)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "webby/android")
            .setMethodCallHandler { call, result -> dispatch(call, result) }
        EventChannel(flutterEngine.dartExecutor.binaryMessenger, "webby/android/events")
            .setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    eventSink = events
                    bridge.attachEvents(eventCallbacks())
                }

                override fun onCancel(arguments: Any?) {
                    bridge.detachEvents()
                    eventSink = null
                }
            })
    }

    override fun onResume() {
        super.onResume()
        if (::androidWebby.isInitialized) androidWebby.onHostResume()
    }

    override fun onPause() {
        if (::androidWebby.isInitialized) androidWebby.onHostPause()
        super.onPause()
    }

    private fun dispatch(call: MethodCall, result: MethodChannel.Result) {
        val args = HashMap<String, Any?>()
        (call.arguments as? Map<*, *>)?.forEach { (key, value) ->
            if (key is String) args[key] = value
        }
        bridge.call(call.method, args, object : AndroidWebbyBridgeCallbacks {
            override fun success(value: Any?) = result.success(value)
            override fun failure(code: String, message: String) = result.error(code, message, null)
            override fun event(name: String, payload: Map<String, Any?>) = Unit
        })
    }

    private fun eventCallbacks() = object : AndroidWebbyBridgeCallbacks {
        override fun success(value: Any?) = Unit
        override fun failure(code: String, message: String) = Unit
        override fun event(name: String, payload: Map<String, Any?>) {
            eventSink?.success(mapOf("name" to name, "payload" to payload))
        }
    }
}
