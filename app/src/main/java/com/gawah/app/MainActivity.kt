package com.gawah.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.gawah.app.ui.gallery.GalleryActions
import com.gawah.app.ui.gallery.PartsGallery
import com.gawah.app.ui.parts.LocalGlassBlur
import com.gawah.app.ui.parts.blurSupported
import com.gawah.app.ui.theme.AppLanguage
import com.gawah.app.ui.theme.GawahTheme
import com.gawah.app.ui.theme.systemReducesMotion
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale

private enum class Voice { Starting, Ready, Speaking, Missing, Failed }

class MainActivity : ComponentActivity() {

    private var tts: TextToSpeech? = null
    private var voice by mutableStateOf(Voice.Starting)
    private var readStatus by mutableStateOf<String?>(null)
    private var readText by mutableStateOf("")
    private var language by mutableStateOf(AppLanguage.English)
    private var reduceMotion by mutableStateOf(false)
    private var blurOn by mutableStateOf(true)
    private var canBlur = true
    private var sample: Bitmap? = null

    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val prefs by lazy { getSharedPreferences("settings", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Light icons on the dark rooms, drawn edge to edge.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        language = loadLanguage()
        canBlur = blurSupported(this)
        blurOn = canBlur && prefs.getBoolean("blur", true)
        reduceMotion = systemReducesMotion(this)
        sample = assets.open("sample_certificate.png").use { BitmapFactory.decodeStream(it) }
        startVoice()
        setContent {
            GawahTheme(language = language, reduceMotion = reduceMotion) {
                CompositionLocalProvider(LocalGlassBlur provides blurOn) {
                    val voiceLine = stringResource(
                        when (voice) {
                            Voice.Starting -> R.string.p0_voice_starting
                            Voice.Ready -> R.string.p0_voice_ready
                            Voice.Speaking -> R.string.p0_voice_speaking
                            Voice.Missing -> R.string.p0_voice_missing
                            Voice.Failed -> R.string.p0_voice_failed
                        },
                    )
                    PartsGallery(
                        GalleryActions(
                            language = language,
                            onLanguage = ::chooseLanguage,
                            speaking = voice == Voice.Speaking,
                            onSpeak = ::toggleSpeak,
                            voiceLine = voiceLine,
                            onReadSample = ::readSample,
                            readLine = readStatus,
                            readText = readText,
                            blurSupported = canBlur,
                            blurOn = blurOn,
                            onToggleBlur = {
                                blurOn = !blurOn
                                prefs.edit().putBoolean("blur", blurOn).apply()
                            },
                            buildLabel = "Build ${BuildLabel.shortSha(BuildConfig.GIT_SHA)}",
                        ),
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        reduceMotion = systemReducesMotion(this)
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        recognizer.close()
        super.onDestroy()
    }

    // ---- Language: Hindi if the phone is in Hindi, else English; the choice is remembered. ----

    private fun loadLanguage(): AppLanguage = when (prefs.getString("lang", null)) {
        "hi" -> AppLanguage.Hindi
        "en" -> AppLanguage.English
        else -> if (Locale.getDefault().language == "hi") AppLanguage.Hindi else AppLanguage.English
    }

    private fun chooseLanguage(l: AppLanguage) {
        language = l
        prefs.edit().putString("lang", if (l == AppLanguage.Hindi) "hi" else "en").apply()
        applyVoiceLanguage()
    }

    // ---- Voice ----

    private fun startVoice() {
        voice = Voice.Starting
        tts = TextToSpeech(applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS || tts == null) {
                voice = Voice.Failed
                return@TextToSpeech
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) { voice = Voice.Speaking }
                override fun onDone(id: String?) { voice = Voice.Ready }
                override fun onStop(id: String?, interrupted: Boolean) { voice = Voice.Ready }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { voice = Voice.Ready }
            })
            applyVoiceLanguage()
        }
    }

    private fun applyVoiceLanguage() {
        val engine = tts ?: return
        if (voice == Voice.Starting || voice == Voice.Ready || voice == Voice.Missing) {
            voice = when (engine.setLanguage(Locale.forLanguageTag(language.tag))) {
                TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED -> Voice.Missing
                else -> Voice.Ready
            }
        }
    }

    private fun toggleSpeak(text: String) {
        when (voice) {
            Voice.Speaking -> { tts?.stop(); voice = Voice.Ready }
            Voice.Missing -> openVoiceSettings()
            Voice.Failed -> startVoice()
            Voice.Ready -> tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "q")
            Voice.Starting -> Unit
        }
    }

    private fun openVoiceSettings() {
        try {
            startActivity(Intent("com.android.settings.TTS_SETTINGS"))
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    // ---- Reading the bundled sample (Phase 0 check, kept) ----

    private fun readSample() {
        val bmp = sample ?: return
        readStatus = getString(R.string.p0_reading)
        readText = ""
        val t0 = SystemClock.elapsedRealtime()
        recognizer.process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener { result ->
                val lines = result.textBlocks.sumOf { it.lines.size }
                val ms = (SystemClock.elapsedRealtime() - t0).toInt()
                readStatus = getString(R.string.p0_read_result, lines, ms)
                readText = result.text
            }
            .addOnFailureListener { e ->
                readStatus = getString(R.string.p0_read_failed, e.message ?: e.javaClass.simpleName)
            }
    }
}
