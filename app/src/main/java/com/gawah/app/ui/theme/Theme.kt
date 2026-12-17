package com.gawah.app.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.gawah.app.R
import java.util.Locale

// ---- Colours (from the design; no Material defaults) ----
object Palette {
    val Night = Color(0xFF061317)
    val HomeLight = Color(0xFF1B4A4B)
    val HomeMid = Color(0xFF0D2A2F)
    val DiffersRoom = Color(0xFF2C1016)
    val DiffersDeep = Color(0xFF1A0A0E)
    val Ivory = Color(0xFFF4EEE1)
    val Muted = Color(0xFFB4BDB7)
    val Soft = Color(0xFFD3D8D2)
    val Gold = Color(0xFFF2C873)
    val TheirPaper = Color(0xFFFFB59A)
    val Match = Color(0xFFA9DDBD)
    val InkOnLight = Color(0xFF0B1A1D)

    val GlassFill = Ivory.copy(alpha = 0.11f)
    val GlassEdge = Ivory.copy(alpha = 0.20f)
    val Hairline = Ivory.copy(alpha = 0.18f)
}

// ---- Type ----
val Hind = FontFamily(
    Font(R.font.hind_regular, FontWeight.Normal),
    Font(R.font.hind_medium, FontWeight.Medium),
    Font(R.font.hind_semibold, FontWeight.SemiBold),
)
val Tiro = FontFamily(
    Font(R.font.tiro_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.tiro_italic, FontWeight.Normal, FontStyle.Italic),
)

/** Nothing under 16 sp. Tiro for titles, questions and numbers; Hind for everything else. */
object Type {
    val HomeTitle = TextStyle(fontFamily = Tiro, fontSize = 43.sp, lineHeight = 48.sp, letterSpacing = (-0.015).em, color = Palette.Ivory)
    val Title = TextStyle(fontFamily = Tiro, fontSize = 39.sp, lineHeight = 46.sp, letterSpacing = (-0.015).em, color = Palette.Ivory)
    val Question = TextStyle(fontFamily = Tiro, fontSize = 27.sp, lineHeight = 36.sp, color = Palette.Ivory)
    val CardTitle = TextStyle(fontFamily = Tiro, fontSize = 31.sp, lineHeight = 37.sp, color = Palette.Ivory)
    val BigNumber = TextStyle(fontFamily = Tiro, fontSize = 100.sp, lineHeight = 104.sp, letterSpacing = (-0.04).em, color = Palette.Gold)
    val Value = TextStyle(fontFamily = Tiro, fontSize = 36.sp, lineHeight = 40.sp, color = Palette.Gold)
    val Wordmark = TextStyle(fontFamily = Tiro, fontSize = 27.sp, lineHeight = 32.sp, color = Palette.Ivory)
    val Wheel = TextStyle(fontFamily = Tiro, fontSize = 32.sp, lineHeight = 40.sp, color = Palette.Ivory, fontFeatureSettings = "tnum")

    val Body = TextStyle(fontFamily = Hind, fontSize = 18.sp, lineHeight = 26.sp, color = Palette.Muted)
    val Label = TextStyle(fontFamily = Hind, fontSize = 17.sp, lineHeight = 23.sp, color = Palette.Ivory)
    val Small = TextStyle(fontFamily = Hind, fontSize = 16.sp, lineHeight = 22.sp, color = Palette.Muted)
    val Button = TextStyle(fontFamily = Hind, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 24.sp, color = Palette.InkOnLight)
    val GlassButton = TextStyle(fontFamily = Hind, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 22.sp, color = Palette.Ivory)
    val Switch = TextStyle(fontFamily = Hind, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp)
}

object Dimens {
    val CardCorner = 36.dp
    val CardGap = 10.dp
    val InnerCorner = 26.dp // 36 - 10
    val MainButtonHeight = 62.dp
    val GlassButtonHeight = 56.dp
    val SmallControl = 48.dp
    val Edge = 16.dp
    val TextEdge = 20.dp
    val GlassBlur = 22.dp
}

object Motion {
    /** The design's switch curve: cubic-bezier(.34,1.4,.5,1) over 420 ms. A spring-like overshoot. */
    val SpringEase = CubicBezierEasing(0.34f, 1.4f, 0.5f, 1f)
    const val SWITCH_MS = 420
}

/** True when the phone's animator duration scale is 0: show end states, no motion. */
val LocalReduceMotion = staticCompositionLocalOf { false }

fun systemReducesMotion(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

// ---- Language ----
/** Screen and voice language. [native] is the name in its own script, shown in the picker. */
enum class AppLanguage(val tag: String, val native: String) {
    English("en-IN", "English"),
    Hindi("hi-IN", "हिन्दी"),
    Marathi("mr-IN", "मराठी"),
    Bengali("bn-IN", "বাংলা"),
    Tamil("ta-IN", "தமிழ்"),
    Telugu("te-IN", "తెలుగు"),
    Kannada("kn-IN", "ಕನ್ನಡ"),
    Malayalam("ml-IN", "മലയാളം");

    val code: String get() = tag.substringBefore('-')

    companion object {
        fun of(code: String?): AppLanguage? = entries.firstOrNull { it.code == code }
    }
}

/** The Indian language the person last chose: the other side of every English switch. */
val LocalRegional = staticCompositionLocalOf { AppLanguage.Hindi }

private class LocalizedContext(base: Context, private val res: Resources) : ContextWrapper(base) {
    override fun getResources(): Resources = res
}

@Composable
fun GawahTheme(language: AppLanguage, reduceMotion: Boolean, content: @Composable () -> Unit) {
    val base = LocalContext.current
    val systemConfig = LocalConfiguration.current
    val config = remember(language, systemConfig) {
        Configuration(systemConfig).apply { setLocale(Locale.forLanguageTag(language.tag)) }
    }
    val context = remember(base, config) {
        LocalizedContext(base, base.createConfigurationContext(config).resources)
    }
    CompositionLocalProvider(
        LocalContext provides context,
        LocalConfiguration provides config,
        LocalReduceMotion provides reduceMotion,
        LocalContentColor provides Palette.Ivory,
        LocalTextStyle provides Type.Body,
        content = content,
    )
}
