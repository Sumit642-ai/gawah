package com.gawah.app

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gawah.app.ui.GawahApp
import com.gawah.app.ui.Speaker
import com.gawah.app.ui.parts.LocalGlassBlur
import com.gawah.app.ui.parts.blurSupported
import com.gawah.app.ui.theme.AppLanguage
import com.gawah.app.ui.theme.GawahTheme
import com.gawah.app.ui.theme.LocalRegional
import com.gawah.app.ui.theme.systemReducesMotion
import java.util.Locale

class MainActivity : ComponentActivity() {

    private var language by mutableStateOf(AppLanguage.English)
    private var regional by mutableStateOf(AppLanguage.Hindi)
    private var reduceMotion by mutableStateOf(false)
    private var blurOn by mutableStateOf(true)
    private var canBlur = true
    private lateinit var speaker: Speaker

    private val prefs by lazy { getSharedPreferences("settings", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Light icons on the dark rooms, drawn edge to edge.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        language = loadLanguage()
        // Debug builds only: CI opens screens directly to take screenshots. Only on a fresh start,
        // so a rotation or a restore after the app was stopped behaves as it would for a person.
        val debugScreen = if (BuildConfig.DEBUG && savedInstanceState == null) intent.getStringExtra("gawah.screen") else null
        if (BuildConfig.DEBUG) AppLanguage.of(intent.getStringExtra("gawah.lang"))?.let { language = it }
        regional = AppLanguage.of(prefs.getString("regional", null)) ?: AppLanguage.Hindi
        if (language != AppLanguage.English) regional = language
        canBlur = blurSupported(this)
        blurOn = canBlur && prefs.getBoolean("blur", true)
        reduceMotion = systemReducesMotion(this)
        speaker = Speaker(this)
        speaker.setLanguage(language)
        setContent {
            GawahTheme(language = language, reduceMotion = reduceMotion) {
                CompositionLocalProvider(LocalGlassBlur provides blurOn, LocalRegional provides regional) {
                    GawahApp(
                        language = language,
                        onLanguage = ::chooseLanguage,
                        speaker = speaker,
                        blur = canBlur to blurOn,
                        onToggleBlur = {
                            blurOn = !blurOn
                            prefs.edit().putBoolean("blur", blurOn).apply()
                        },
                        debugScreen = debugScreen,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        reduceMotion = systemReducesMotion(this)
        speaker.setLanguage(language) // a voice may have been installed meanwhile
    }

    override fun onDestroy() {
        speaker.shutdown()
        super.onDestroy()
    }

    /** The phone's language if the app has it, else English; the user's choice is remembered. */
    private fun loadLanguage(): AppLanguage =
        AppLanguage.of(prefs.getString("lang", null))
            ?: AppLanguage.of(Locale.getDefault().language)
            ?: AppLanguage.English

    private fun chooseLanguage(l: AppLanguage) {
        language = l
        if (l != AppLanguage.English) regional = l
        prefs.edit().putString("lang", l.code).putString("regional", regional.code).apply()
        speaker.setLanguage(l)
    }
}
