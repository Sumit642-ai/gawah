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
import com.gawah.app.core.Deskew
import com.gawah.app.core.ParsedPaper
import com.gawah.app.core.Pt
import com.gawah.app.core.RawText
import com.gawah.app.ui.theme.AppLanguage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.gawah.app.core.TwoReaders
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
    /** Hindi and Marathi papers. Loaded only when a paper needs it. */
    private val hindiClient by lazy { TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()) }

    /** Lines with their four corners and their words, as the recogniser found them on the photo. */
    suspend fun read(bitmap: Bitmap, devanagari: Boolean = false): List<RawText> = suspendCancellableCoroutine { cont ->
        (if (devanagari) hindiClient else client).process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { text ->
                fun corners(c: Array<android.graphics.Point>?) = c?.map { Pt(it.x.toDouble(), it.y.toDouble()) }.orEmpty()
                val lines = text.textBlocks.flatMap { b -> b.lines }.map { l ->
                    RawText(l.text, corners(l.cornerPoints), l.elements.map { e -> RawText(e.text, corners(e.cornerPoints)) })
                }
                cont.resume(lines)
            }
            .addOnFailureListener { cont.resumeWithException(it) }
    }

    /** Reads and parses: levels a tilted photo first, and gives the boxes back on the photo. */
    suspend fun readPaper(bitmap: Bitmap): ParsedPaper {
        val raw = read(bitmap)
        if (com.gawah.app.BuildConfig.DEBUG) raw.forEach { l ->
            android.util.Log.d("Gawah", "line '${l.text}' ${l.corners.firstOrNull()}")
        }
        val reading = Deskew.reading(raw, bitmap.width, bitmap.height)
        Readings.keep(reading)
        val latin = reading.parsed
        if (!TwoReaders.needsSecond(latin)) return latin
        // Few entries found: the paper may be in Hindi or Marathi. Read it again in Devanagari.
        val hindi = runCatching { read(bitmap, devanagari = true) }.getOrNull()
        return TwoReaders.pick(latin, hindi, bitmap.width, bitmap.height)
    }
}

/**
 * The lines behind the last paper read, for learning from the person's corrections. Only for a
 * paper read in English letters: a Hindi reading (a different result object) finds nothing here.
 */
object Readings {
    @Volatile private var last: com.gawah.app.core.Reading? = null

    fun keep(r: com.gawah.app.core.Reading) { last = r }

    fun of(p: com.gawah.app.core.ParsedPaper?): com.gawah.app.core.Reading? = last?.takeIf { p != null && it.parsed === p }
}

/**
 * The made-up sample paper for "Try a sample": in Hindi when the app is in Hindi or Marathi
 * (values-hi, values-mr), so the Hindi reader can be seen; the values are the same in both.
 * [context] must be the screen's context, which carries the app's language.
 */
fun sampleAsset(context: Context): String =
    if (context.resources.getBoolean(com.gawah.app.R.bool.hindi_sample)) "sample_certificate_hi.png" else "sample_certificate.png"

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
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    /** The speech engine reports from its own thread; the screen state changes on the main one. */
    private fun post(s: State) { main.post { state = s } }

    init { start() }

    private fun start() {
        state = State.Starting
        tts = TextToSpeech(app) { status ->
            if (status != TextToSpeech.SUCCESS) { state = State.Failed; return@TextToSpeech }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = post(State.Speaking)
                override fun onDone(id: String?) = post(State.Ready)
                override fun onStop(id: String?, interrupted: Boolean) = post(State.Ready)
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) = post(State.Ready)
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
        val result = runCatching { engine.setLanguage(Locale.forLanguageTag(l.tag)) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        // A voice can be listed but not downloaded yet; this app cannot download it, so it counts as missing.
        val notInstalled = runCatching {
            engine.voice?.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true
        }.getOrDefault(false)
        state = when {
            result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED || notInstalled -> State.Missing
            else -> State.Ready
        }
    }

    /** Speaks, or stops if already speaking. With no voice for the language, opens voice settings. */
    fun toggle(text: String, context: Context) {
        when (state) {
            State.Speaking -> { tts?.stop(); state = State.Ready }
            State.Missing -> openVoiceSettings(context)
            State.Failed -> start()
            State.Ready -> if (tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "q") == TextToSpeech.ERROR) setLanguage(language)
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
