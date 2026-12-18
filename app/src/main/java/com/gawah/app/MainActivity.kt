package com.gawah.app

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.gawah.app.core.LockTimer
import com.gawah.app.ui.GawahApp
import com.gawah.app.ui.LockUi
import com.gawah.app.ui.PhoneUnlock
import com.gawah.app.ui.Speaker
import com.gawah.app.ui.parts.LocalGlassBlur
import com.gawah.app.ui.parts.blurSupported
import com.gawah.app.ui.screens.LockScreen
import com.gawah.app.ui.theme.AppLanguage
import com.gawah.app.ui.theme.GawahTheme
import com.gawah.app.ui.theme.LocalRegional
import com.gawah.app.ui.theme.systemReducesMotion
import java.util.Locale

/**
 * Lives as long as the app's process. A turned screen rebuilds the activity but keeps this,
 * so it stays unlocked; if Android ends the process, this is reset and the lock closes again.
 */
private object LockMemory {
    var alive = false
    var locked = false
    val timer = LockTimer()
}

class MainActivity : ComponentActivity() {

    private var language by mutableStateOf(AppLanguage.English)
    private var regional by mutableStateOf(AppLanguage.Hindi)
    private var reduceMotion by mutableStateOf(false)
    private var blurOn by mutableStateOf(true)
    private var canBlur = true
    private lateinit var speaker: Speaker

    // App lock: the phone's own fingerprint, face or PIN. Off until the person turns it on.
    private var lockOn by mutableStateOf(false)
    private var locked by mutableStateOf(false)
    private var lockNote by mutableStateOf<Int?>(null)
    private var askingToTurnOn = false
    private var askedOnOpen = false
    private lateinit var unlock: PhoneUnlock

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
        unlock = PhoneUnlock(this, ::unlockResult)
        lockOn = prefs.getBoolean("lock", false)
        changeLocked(
            when {
                debugScreen == "lock" -> true
                debugScreen != null -> false
                savedInstanceState != null && LockMemory.alive -> LockMemory.locked // screen turned
                else -> lockOn // opened fresh, or Android had ended the app
            },
        )
        LockMemory.alive = true
        hideFromRecents(lockOn)
        speaker = Speaker(this)
        speaker.setLanguage(language)
        setContent {
            GawahTheme(language = language, reduceMotion = reduceMotion) {
                CompositionLocalProvider(LocalGlassBlur provides blurOn, LocalRegional provides regional) {
                    Box(Modifier.fillMaxSize()) {
                        // While locked, TalkBack must not read what is under the lock either.
                        Box(Modifier.fillMaxSize().then(if (locked) Modifier.clearAndSetSemantics { } else Modifier)) {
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
                                lock = LockUi(
                                    on = lockOn,
                                    note = lockNote,
                                    onToggle = ::toggleLock,
                                    onNoteSeen = { lockNote = null },
                                ),
                            )
                        }
                        if (locked) LockScreen(onUnlock = ::askToOpen)
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (LockMemory.timer.cameBack(lockOn, SystemClock.elapsedRealtime())) changeLocked(true)
    }

    override fun onResume() {
        super.onResume()
        reduceMotion = systemReducesMotion(this)
        speaker.setLanguage(language) // a voice may have been installed meanwhile
        // Ask once each time the lock closes; after that the Unlock button asks again.
        if (locked && lockOn && !askedOnOpen && !unlock.busy) {
            askedOnOpen = true
            askToOpen()
        }
    }

    override fun onStop() {
        super.onStop()
        // The phone's own PIN page also sends Gawah to the background; that trip does not count.
        if (unlock.busy || isChangingConfigurations) LockMemory.timer.forget()
        else LockMemory.timer.left(SystemClock.elapsedRealtime())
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

    private fun changeLocked(value: Boolean) {
        if (value && !locked) askedOnOpen = false
        locked = value
        LockMemory.locked = value
    }

    private fun changeLockOn(value: Boolean) {
        lockOn = value
        prefs.edit().putBoolean("lock", value).apply()
        hideFromRecents(value)
    }

    /** With the lock on, the recent-apps list shows a blank card instead of the gold record (Android 13+). */
    private fun hideFromRecents(value: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!value)
    }

    private fun askToOpen() {
        askingToTurnOn = false
        unlock.ask(getString(R.string.lock_prompt_open), getString(R.string.lock_prompt_line), getString(R.string.lock_use_pin))
    }

    private fun toggleLock() {
        lockNote = null
        if (lockOn) {
            changeLockOn(false)
            lockNote = R.string.lock_turned_off
        } else {
            // Turning it on needs one good unlock first, so nobody is locked out by mistake.
            askingToTurnOn = true
            unlock.ask(getString(R.string.lock_prompt_on), getString(R.string.lock_prompt_line), getString(R.string.lock_use_pin))
        }
    }

    private fun unlockResult(r: PhoneUnlock.Result) {
        if (askingToTurnOn) {
            askingToTurnOn = false
            when (r) {
                PhoneUnlock.Result.Passed -> { changeLockOn(true); lockNote = R.string.lock_turned_on }
                PhoneUnlock.Result.NoScreenLock -> lockNote = R.string.lock_need_screen_lock
                PhoneUnlock.Result.Cancelled -> Unit
            }
            return
        }
        when (r) {
            PhoneUnlock.Result.Passed -> changeLocked(false)
            // The phone's screen lock was removed. Never lock a person out of their own record.
            PhoneUnlock.Result.NoScreenLock -> {
                if (lockOn) { changeLockOn(false); lockNote = R.string.lock_removed }
                changeLocked(false)
            }
            PhoneUnlock.Result.Cancelled -> Unit // stay locked; the Unlock button asks again
        }
    }

    private fun chooseLanguage(l: AppLanguage) {
        language = l
        if (l != AppLanguage.English) regional = l
        prefs.edit().putString("lang", l.code).putString("regional", regional.code).apply()
        speaker.setLanguage(l)
    }
}
