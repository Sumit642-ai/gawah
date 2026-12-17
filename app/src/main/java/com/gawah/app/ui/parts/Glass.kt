package com.gawah.app.ui.parts

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.Palette
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/** The room's blur source. Null outside a [Room]: glass then falls back to a solid tint. */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/** Whether real blur is on. Off below Android 12 and on low-memory phones. */
val LocalGlassBlur = staticCompositionLocalOf { true }

fun blurSupported(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    return am?.isLowRamDevice != true
}

/**
 * Glass surface: ivory at 11% fill, ivory at 20% for a 1 dp border, blur 22.
 * Without blur the same shape gets the same tint, so text stays readable either way.
 */
@Composable
fun Modifier.glass(shape: Shape, fill: Color = Palette.GlassFill): Modifier {
    val haze = LocalHazeState.current
    val blurOn = LocalGlassBlur.current
    val surface = if (haze != null && blurOn) {
        this.clip(shape).hazeEffect(
            state = haze,
            style = HazeStyle(
                backgroundColor = Palette.Night,
                tints = listOf(HazeTint(fill)),
                blurRadius = Dimens.GlassBlur,
                noiseFactor = 0f,
                fallbackTint = HazeTint(fill),
            ),
        )
    } else {
        this.clip(shape).background(fill, shape)
    }
    return surface.border(1.dp, Palette.GlassEdge, shape)
}

/**
 * A full-screen room: draws [background] edge to edge (and lets glass blur it),
 * then lays [content] inside the safe area (status bar, cut-out, navigation bar).
 */
@Composable
fun Room(
    modifier: Modifier = Modifier,
    background: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val haze = remember { HazeState() }
    Box(modifier.fillMaxSize().background(Palette.Night)) {
        Box(Modifier.matchParentSize().hazeSource(haze), content = background)
        CompositionLocalProvider(LocalHazeState provides haze) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), content = content)
        }
    }
}

/**
 * CSS-like elliptical radial gradient: `radial-gradient(rx% ry% at cx% cy%, stops)`.
 * rx is a fraction of width, ry of height, centre given as fractions.
 */
fun Modifier.ellipticGlow(
    cx: Float, cy: Float, rx: Float, ry: Float,
    vararg stops: Pair<Float, Color>,
): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val center = Offset(w * cx, h * cy)
    val radiusY = (h * ry).coerceAtLeast(1f)
    val scaleX = (w * rx) / radiusY
    val brush = Brush.radialGradient(colorStops = stops, center = center, radius = radiusY)
    onDrawBehind {
        withTransform({ scale(scaleX = scaleX, scaleY = 1f, pivot = center) }) {
            val left = center.x - center.x / scaleX
            val right = center.x + (w - center.x) / scaleX
            drawRect(brush, topLeft = Offset(left, 0f), size = Size(right - left, h))
        }
    }
}

/**
 * Column that fills the screen and spreads its children with [arrangement];
 * when the content is taller (big fonts, small phones) it scrolls instead of cutting text.
 */
@Composable
fun FitColumn(
    modifier: Modifier = Modifier,
    arrangement: androidx.compose.foundation.layout.Arrangement.Vertical = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.(maxHeight: androidx.compose.ui.unit.Dp) -> Unit,
) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        androidx.compose.foundation.layout.Column(
            Modifier
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .heightIn(min = h)
                .then(modifier),
            verticalArrangement = arrangement,
        ) { content(h) }
    }
}
