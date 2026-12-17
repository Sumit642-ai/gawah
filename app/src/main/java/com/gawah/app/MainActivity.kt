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
import com.gawah.app.ui.theme.systemReducesMotion
import java.util.Locale

class MainActivity : ComponentActivity() {

    private var language by mutableStateOf(AppLanguage.English)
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
        if (BuildConfig.DEBUG) when (intent.getStringExtra("gawah.lang")) {
            "hi" -> language = AppLanguage.Hindi
            "en" -> language = AppLanguage.English
        }
        canBlur = blurSupported(this)
        blurOn = canBlur && prefs.getBoolean("blur", true)
        reduceMotion = systemReducesMotion(this)
        speaker = Speaker(this)
        speaker.setLanguage(language)
        setContent {
            GawahTheme(language = language, reduceMotion = reduceMotion) {
                CompositionLocalProvider(LocalGlassBlur provides blurOn) {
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

    /** Hindi if the phone is in Hindi, else English; the user's choice is remembered. */
    private fun loadLanguage(): AppLanguage = when (prefs.getString("lang", null)) {
        "hi" -> AppLanguage.Hindi
        "en" -> AppLanguage.English
        else -> if (Locale.getDefault().language == "hi") AppLanguage.Hindi else AppLanguage.English
    }

    private fun chooseLanguage(l: AppLanguage) {
        language = l
        prefs.edit().putString("lang", if (l == AppLanguage.Hindi) "hi" else "en").apply()
        speaker.setLanguage(l)
    }
}
