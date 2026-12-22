package com.bbb.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/**
 * Phone features written in Swift (iosApp/iosApp/Hooks.swift): barcode scanner (VisionKit),
 * speech (Speech framework) and camera. Swift calls back on the main thread.
 */
interface IosHooks {
    fun scanBarcode(callback: IosResult)
    /** [oneShot]: stop after the first pause (a food name); otherwise keep going until stopListening(). */
    fun startListening(oneShot: Boolean, callback: IosSpeech)
    fun stopListening()
    fun takePhoto(callback: IosResult)
    /** Text in the photo at [path], one line per row: "left\ttop\theight\ttext" (0–1, top-left origin). */
    fun readText(path: String, callback: IosResult)
}

interface IosResult {
    fun success(value: String)
    fun failure(message: String)
}

interface IosSpeech {
    fun heard(text: String)
    fun finished(text: String)
    fun failure(message: String)
}

object IosBridge {
    var hooks: IosHooks? = null
}

/** Called from Swift (iOSApp.swift). */
fun MainViewController(hooks: IosHooks): UIViewController {
    IosBridge.hooks = hooks
    return ComposeUIViewController { App() }
}

private class IosDeviceActions : DeviceActions {
    private var prompt by mutableStateOf<String?>(null)
    override val listeningPrompt: String? get() = prompt

    private fun hooks(onError: (String) -> Unit): IosHooks? = IosBridge.hooks.also { if (it == null) onError("Not available on this phone.") }

    override fun scanBarcode(onCode: (String) -> Unit, onError: (String) -> Unit) {
        hooks(onError)?.scanBarcode(object : IosResult {
            override fun success(value: String) = onCode(value)
            override fun failure(message: String) = onError(message)
        })
    }

    override fun hearOnce(prompt: String, onText: (String) -> Unit, onError: (String) -> Unit) {
        val h = hooks(onError) ?: return
        this.prompt = prompt
        h.startListening(true, object : IosSpeech {
            override fun heard(text: String) {}
            override fun finished(text: String) {
                this@IosDeviceActions.prompt = null
                if (text.isNotBlank()) onText(text)
            }
            override fun failure(message: String) {
                this@IosDeviceActions.prompt = null
                onError(message)
            }
        })
    }

    override fun startListening(onText: (String) -> Unit, onDone: (String) -> Unit, onError: (String) -> Unit) {
        hooks(onError)?.startListening(false, object : IosSpeech {
            override fun heard(text: String) = onText(text)
            override fun finished(text: String) = onDone(text)
            override fun failure(message: String) = onError(message)
        })
    }

    override fun stopListening() {
        IosBridge.hooks?.stopListening()
    }

    override fun readText(path: String, onLines: (List<TextLine>) -> Unit, onError: (String) -> Unit) {
        hooks(onError)?.readText(path, object : IosResult {
            override fun success(value: String) = onLines(value.lines().mapNotNull { row ->
                val p = row.split('\t', limit = 4)
                if (p.size < 4) null
                else TextLine(p[3], p[0].toFloatOrNull() ?: 0f, p[1].toFloatOrNull() ?: 0f, p[2].toFloatOrNull() ?: 0f)
            })
            override fun failure(message: String) = onError(message)
        })
    }

    override fun takePhoto(onPath: (String) -> Unit, onError: (String) -> Unit) {
        hooks(onError)?.takePhoto(object : IosResult {
            override fun success(value: String) = onPath(value)
            override fun failure(message: String) = onError(message)
        })
    }
}

@Composable
actual fun rememberDeviceActions(): DeviceActions = remember { IosDeviceActions() }
