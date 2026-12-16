package com.gawah.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale

private val Night = Color(0xFF061317)
private val Ivory = Color(0xFFF4EEE1)
private val Muted = Color(0xFFB4BDB7)
private val Gold = Color(0xFFF2C873)
private val InkOnLight = Color(0xFF0B1A1D)

private val Hind = FontFamily(
    Font(R.font.hind_regular, FontWeight.Normal),
    Font(R.font.hind_medium, FontWeight.Medium),
    Font(R.font.hind_semibold, FontWeight.SemiBold),
)
private val Tiro = FontFamily(
    Font(R.font.tiro_regular, FontWeight.Normal),
    Font(R.font.tiro_italic, FontWeight.Normal, FontStyle.Italic),
)

private enum class Voice { Starting, Ready, Speaking, Missing, Failed }

class MainActivity : ComponentActivity() {

    private var tts: TextToSpeech? = null
    private var voice by mutableStateOf(Voice.Starting)
    private var readStatus by mutableStateOf<String?>(null)
    private var readText by mutableStateOf("")
    private var sample: Bitmap? = null

    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        sample = assets.open("sample_certificate.png").use { BitmapFactory.decodeStream(it) }
        startVoice()
        setContent { PhaseZeroScreen() }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        recognizer.close()
        super.onDestroy()
    }

    private fun startVoice() {
        voice = Voice.Starting
        tts = TextToSpeech(applicationContext) { status ->
            val engine = tts
            voice = if (status != TextToSpeech.SUCCESS || engine == null) {
                Voice.Failed
            } else {
                when (engine.setLanguage(Locale.forLanguageTag("hi-IN"))) {
                    TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED -> Voice.Missing
                    else -> Voice.Ready
                }
            }
            engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) { voice = Voice.Speaking }
                override fun onDone(id: String?) { voice = Voice.Ready }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { voice = Voice.Ready }
            })
        }
    }

    private fun speakHindi() {
        when (voice) {
            Voice.Missing -> openVoiceSettings()
            Voice.Failed -> startVoice()
            Voice.Ready, Voice.Speaking ->
                tts?.speak(getString(R.string.p0_hindi_sentence), TextToSpeech.QUEUE_FLUSH, null, "p0")
            Voice.Starting -> Unit
        }
    }

    private fun openVoiceSettings() {
        try {
            startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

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

    @Composable
    private fun PhaseZeroScreen() {
        Box(
            Modifier
                .fillMaxSize()
                .background(Night)
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(R.string.p0_title),
                    style = TextStyle(fontFamily = Tiro, fontSize = 36.sp, color = Ivory, lineHeight = 44.sp),
                )
                Text(
                    stringResource(R.string.p0_commit, BuildLabel.shortSha(BuildConfig.GIT_SHA)),
                    style = TextStyle(fontFamily = Hind, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = Gold),
                )

                Spacer(Modifier.height(8.dp))
                MainButton(stringResource(R.string.p0_speak), onClick = ::speakHindi)
                val voiceLine = when (voice) {
                    Voice.Starting -> R.string.p0_voice_starting
                    Voice.Ready -> R.string.p0_voice_ready
                    Voice.Speaking -> R.string.p0_voice_speaking
                    Voice.Missing -> R.string.p0_voice_missing
                    Voice.Failed -> R.string.p0_voice_failed
                }
                Text(
                    stringResource(voiceLine),
                    style = body(Muted),
                    modifier = if (voice == Voice.Missing) Modifier.clickable { openVoiceSettings() } else Modifier,
                )

                Spacer(Modifier.height(8.dp))
                GlassButton(stringResource(R.string.p0_read), onClick = ::readSample)
                sample?.let {
                    Image(
                        it.asImageBitmap(),
                        contentDescription = stringResource(R.string.p0_sample_label),
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp)),
                    )
                }
                readStatus?.let { Text(it, style = body(Ivory)) }
                if (readText.isNotEmpty()) {
                    Text(
                        readText,
                        style = body(Ivory),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(Ivory.copy(alpha = 0.11f))
                            .border(BorderStroke(1.dp, Ivory.copy(alpha = 0.20f)), RoundedCornerShape(26.dp))
                            .padding(18.dp),
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.p0_offline), style = body(Muted))
            }
        }
    }

    private fun body(color: Color) = TextStyle(fontFamily = Hind, fontSize = 17.sp, lineHeight = 26.sp, color = color)

    @Composable
    private fun MainButton(label: String, onClick: () -> Unit) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 62.dp)
                .clip(RoundedCornerShape(31.dp))
                .background(Ivory)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = TextStyle(fontFamily = Hind, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = InkOnLight),
            )
        }
    }

    @Composable
    private fun GlassButton(label: String, onClick: () -> Unit) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 62.dp)
                .clip(RoundedCornerShape(31.dp))
                .background(Ivory.copy(alpha = 0.11f))
                .border(BorderStroke(1.dp, Ivory.copy(alpha = 0.20f)), RoundedCornerShape(31.dp))
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = TextStyle(fontFamily = Hind, fontWeight = FontWeight.Medium, fontSize = 19.sp, color = Ivory),
            )
        }
    }
}
