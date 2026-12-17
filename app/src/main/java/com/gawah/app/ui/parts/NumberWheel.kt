package com.gawah.app.ui.parts

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import com.gawah.app.ui.theme.LocalReduceMotion
import com.gawah.app.ui.theme.Type
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Rows visible in a wheel. The middle one is the selected value. */
const val WHEEL_ROWS = 5

/** Row height: 48 dp, taller when the font is scaled up so text is never cut. */
@Composable
fun wheelRowHeight(): Dp = with(LocalDensity.current) { max(48.dp, 42.sp.toDp()) }

/** Glass band marking the selected row. Draw it once behind a row of wheels. */
@Composable
fun WheelBand(modifier: Modifier = Modifier) {
    val row = wheelRowHeight()
    Box(modifier.fillMaxWidth().height(row).glass(RoundedCornerShape(16.dp)))
}

/** Distance of item [index] from the viewport centre, in rows. Large when it is off screen. */
private fun LazyListState.rowsFromCenter(index: Int): Float {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return 9f
    val vc = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    return (item.offset + item.size / 2f - vc) / item.size.coerceAtLeast(1)
}

private fun LazyListState.centerIndex(): Int {
    val info = layoutInfo
    val vc = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    return info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2f - vc) }?.index ?: firstVisibleItemIndex
}

/**
 * A real fling list that snaps. Rows curve away and fade; one light haptic tick per value.
 * TalkBack treats it as an adjustable control: swipe up/down (or volume keys) to change it.
 *
 * [onSelect] fires live while the wheel moves, so totals can update as it turns.
 */
@Composable
fun NumberWheel(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    centerScale: (Int) -> Float = { 1f },
) {
    val row = wheelRowHeight()
    val reduce = LocalReduceMotion.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val safeSelected = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val state = rememberLazyListState(initialFirstVisibleItemIndex = safeSelected)
    val fling = rememberSnapFlingBehavior(state)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentItems by rememberUpdatedState(items)
    val center by remember { derivedStateOf { state.centerIndex() } }

    // One tick per value passed, and live selection.
    LaunchedEffect(state) {
        snapshotFlow { state.centerIndex() }
            .distinctUntilChanged()
            .drop(1)
            .collect { i ->
                if (i in currentItems.indices) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    currentOnSelect(i)
                }
            }
    }

    // Outside changes (e.g. stones clamped below weight) move the wheel when it is still.
    LaunchedEffect(safeSelected, items.size) {
        if (!state.isScrollInProgress && state.centerIndex() != safeSelected) {
            if (reduce) state.scrollToItem(safeSelected) else state.animateScrollToItem(safeSelected)
        }
    }

    fun goTo(i: Int) {
        val t = i.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        scope.launch { if (reduce) state.scrollToItem(t) else state.animateScrollToItem(t) }
        currentOnSelect(t)
    }

    val shown = items.getOrNull(center).orEmpty()
    LazyColumn(
        state = state,
        flingBehavior = fling,
        contentPadding = PaddingValues(vertical = row * (WHEEL_ROWS / 2)),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .height(row * WHEEL_ROWS)
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = shown
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = center.toFloat(),
                    range = 0f..(items.size - 1).coerceAtLeast(1).toFloat(),
                    steps = (items.size - 2).coerceAtLeast(0),
                )
                setProgress { v -> goTo(v.roundToInt()); true }
            },
    ) {
        items(count = items.size, key = { it }) { i ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(row)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { goTo(i) }
                    .graphicsLayer {
                        val d = state.rowsFromCenter(i)
                        val a = abs(d).coerceAtMost(3f)
                        rotationX = (-22f * d).coerceIn(-70f, 70f)
                        alpha = when {
                            a <= 1f -> 1f - 0.38f * a
                            a <= 2f -> 0.62f - 0.34f * (a - 1f)
                            else -> (0.28f * (3f - a)).coerceAtLeast(0f)
                        }
                        val s = when {
                            a <= 1f -> 1f - 0.25f * a
                            a <= 2f -> 0.75f - 0.125f * (a - 1f)
                            else -> 0.625f
                        }
                        val cs = 1f + (centerScale(i) - 1f) * (1f - a.coerceAtMost(1f))
                        scaleX = s * cs
                        scaleY = s * cs
                        cameraDistance = 10f * density
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(items[i], style = Type.Wheel, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
            }
        }
    }
}
