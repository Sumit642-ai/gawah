package com.gawah.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.exifinterface.media.ExifInterface
import com.gawah.app.core.OcrLine
import com.gawah.app.ui.theme.AppLanguage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Bundled ML Kit text recognition. Runs on the phone; nothing is sent anywhere. */
object Ocr {
    private val client by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    suspend fun read(bitmap: Bitmap): List<OcrLine> = suspendCancellableCoroutine { cont ->
        client.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { text ->
                val lines = text.textBlocks.flatMap { b -> b.lines }.mapNotNull { l ->
                    val r = l.boundingBox ?: return@mapNotNull null
                    OcrLine(l.text, r.left, r.top, r.right, r.bottom)
                }
                cont.resume(lines)
            }
            .addOnFailureListener { cont.resumeWithException(it) }
    }
}

/** Loads photos upright and no bigger than needed. */
object Images {
    private const val MAX_SIDE = 2000

    suspend fun fromFile(path: String): Bitmap? = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.exists()) return@withContext null
        val rotation = runCatching { ExifInterface(path).rotationDegrees }.getOrDefault(0)
        decode({ f.inputStream() }, rotation)
    }

    suspend fun fromUri(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val rotation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        }.getOrDefault(0)
        decode({ context.contentResolver.openInputStream(uri) ?: throw IllegalStateException("no stream") }, rotation)
    }

    suspend fun fromAsset(context: Context, name: String): Bitmap? = withContext(Dispatchers.IO) {
        decode({ context.assets.open(name) }, 0)
    }

    /** Copies a picked photo into app-private storage, so the record keeps working if the original goes. */
    suspend fun copyToPrivate(context: Context, uri: Uri, dest: File): File? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input -> dest.outputStream().use { input.copyTo(it) } }
            dest
        }.getOrNull()
    }

    private fun decode(open: () -> InputStream, rotation: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val bmp = open().use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: return@runCatching null
        if (rotation == 0) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
    }.getOrNull()
}

/** The phone's text-to-speech, in Hindi or Indian English. */
class Speaker(context: Context) {
    enum class State { Starting, Ready, Speaking, Missing, Failed }

    var state by mutableStateOf(State.Starting)
        private set
    private var language = AppLanguage.English
    private val app = context.applicationContext
    private var tts: TextToSpeech? = null

    init { start() }

    private fun start() {
        state = State.Starting
        tts = TextToSpeech(app) { status ->
            if (status != TextToSpeech.SUCCESS) { state = State.Failed; return@TextToSpeech }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) { state = State.Speaking }
                override fun onDone(id: String?) { state = State.Ready }
                override fun onStop(id: String?, interrupted: Boolean) { state = State.Ready }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { state = State.Ready }
            })
            state = State.Ready
            setLanguage(language)
        }
    }

    fun setLanguage(l: AppLanguage) {
        language = l
        val engine = tts ?: return
        if (state == State.Starting || state == State.Failed) return
        if (state == State.Speaking) engine.stop()
        state = when (engine.setLanguage(Locale.forLanguageTag(l.tag))) {
            TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED -> State.Missing
            else -> State.Ready
        }
    }

    /** Speaks, or stops if already speaking. With no voice for the language, opens voice settings. */
    fun toggle(text: String, context: Context) {
        when (state) {
            State.Speaking -> { tts?.stop(); state = State.Ready }
            State.Missing -> openVoiceSettings(context)
            State.Failed -> start()
            State.Ready -> tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "q")
            State.Starting -> Unit
        }
    }

    fun stop() { tts?.stop(); if (state == State.Speaking) state = State.Ready }

    fun shutdown() { tts?.stop(); tts?.shutdown() }

    companion object {
        fun openVoiceSettings(context: Context) {
            try {
                context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: ActivityNotFoundException) {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}
