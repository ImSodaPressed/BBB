package com.bbb.app

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Callbacks for whichever request is waiting on an Android activity result. */
private class Pending {
    var hearText: ((String) -> Unit)? = null
    var hearError: ((String) -> Unit)? = null
    var listenText: ((String) -> Unit)? = null
    var listenDone: ((String) -> Unit)? = null
    var listenError: ((String) -> Unit)? = null
    var photoOk: ((String) -> Unit)? = null
    var photoError: ((String) -> Unit)? = null
}

@Composable
actual fun rememberDeviceActions(): DeviceActions {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pending = remember { Pending() }
    // survives the app being closed in the background while the camera is open
    var photoPath by rememberSaveable { mutableStateOf<String?>(null) }

    // Google's speech popup (one phrase)
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val said = if (result.resultCode == Activity.RESULT_OK)
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() else null
        if (!said.isNullOrBlank()) pending.hearText?.invoke(said)
        pending.hearText = null
    }

    fun popup(prompt: String, onText: (String) -> Unit, onError: (String) -> Unit) {
        pending.hearText = onText
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
        try {
            speech.launch(intent)
        } catch (e: ActivityNotFoundException) {
            onError("No speech recognizer on this phone. Install the Google app, or type instead.")
        }
    }

    // in-app listening that keeps going through pauses until Done
    val listener = remember {
        MealListener(ctx,
            onText = { pending.listenText?.invoke(it) },
            onDone = { pending.listenDone?.invoke(it) },
            onError = { pending.listenError?.invoke(it) })
    }
    DisposableEffect(Unit) { onDispose { listener.destroy() } }

    fun startListener() {
        if (!MealListener.available(ctx)) {
            // fall back to the popup (stops at the first pause)
            popup("What are you going to eat?", { pending.listenDone?.invoke(it) }, { pending.listenError?.invoke(it) })
            return
        }
        listener.start()
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListener()
        else popup("What are you going to eat?", { pending.listenDone?.invoke(it) }, { pending.listenError?.invoke(it) })
    }

    // camera app writes the meal photo into our own storage (no camera permission needed)
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = photoPath ?: return@rememberLauncherForActivityResult
        photoPath = null
        scope.launch {
            val kept = ok && withContext(Dispatchers.IO) { runCatching { MealPhotos.shrink(File(path)) }.getOrDefault(false) }
            if (kept) pending.photoOk?.invoke(path) else File(path).delete()
        }
    }

    return remember {
        object : DeviceActions {
            override val listeningPrompt: String? = null

            override fun scanBarcode(onCode: (String) -> Unit, onError: (String) -> Unit) {
                val options = GmsBarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
                    .enableAutoZoom()
                    .build()
                GmsBarcodeScanning.getClient(ctx, options).startScan()
                    .addOnSuccessListener { barcode -> barcode.rawValue?.let(onCode) }
                    .addOnFailureListener { e -> onError(e.message ?: "unknown error") }
            }

            override fun hearOnce(prompt: String, onText: (String) -> Unit, onError: (String) -> Unit) = popup(prompt, onText, onError)

            override fun startListening(onText: (String) -> Unit, onDone: (String) -> Unit, onError: (String) -> Unit) {
                pending.listenText = onText
                pending.listenDone = onDone
                pending.listenError = onError
                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startListener()
                else micPermission.launch(Manifest.permission.RECORD_AUDIO)
            }

            override fun stopListening() = listener.stop()

            override fun readText(path: String, onLines: (List<TextLine>) -> Unit, onError: (String) -> Unit) {
                val image = try {
                    InputImage.fromFilePath(ctx, android.net.Uri.fromFile(File(path)))
                } catch (e: Exception) {
                    onError("Couldn't open the photo."); return
                }
                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
                    .addOnSuccessListener { text ->
                        onLines(text.textBlocks.flatMap { b ->
                            b.lines.map { l ->
                                val r = l.boundingBox
                                TextLine(l.text, (r?.left ?: 0).toFloat(), (r?.top ?: 0).toFloat(), (r?.height() ?: 0).toFloat())
                            }
                        })
                    }
                    .addOnFailureListener { e -> onError(e.message ?: "Couldn't read the photo.") }
            }

            override fun takePhoto(onPath: (String) -> Unit, onError: (String) -> Unit) {
                pending.photoOk = onPath
                pending.photoError = onError
                val f = MealPhotos.newFile(ctx)
                photoPath = f.path
                try {
                    camera.launch(MealPhotos.uriFor(ctx, f))
                } catch (e: ActivityNotFoundException) {
                    photoPath = null
                    onError("No camera app found on this phone.")
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
actual fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) {
    androidx.activity.compose.BackHandler(enabled = enabled, onBack = onBack)
}
