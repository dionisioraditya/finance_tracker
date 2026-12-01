package com.example.financetracker.core.designsystem.components

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.financetracker.core.designsystem.FintechColors

class LazyListScrollOffsetTracker(val listState: LazyListState) {
    private var accumulatedPx by mutableFloatStateOf(0f)

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            accumulatedPx = if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                (accumulatedPx - consumed.y).coerceAtLeast(0f)
            }
            return Offset.Zero
        }
    }

    val scrollOffsetPx: Float
        get() = if (listState.firstVisibleItemIndex == 0) {
            listState.firstVisibleItemScrollOffset.toFloat()
        } else {
            accumulatedPx
        }
}

@Composable
fun rememberLazyListScrollOffsetTracker(
    listState: LazyListState = rememberLazyListState()
): LazyListScrollOffsetTracker {
    return remember(listState) { LazyListScrollOffsetTracker(listState) }
}

@Composable
fun ScrollableGradientContainer(
    scrollOffsetPx: () -> Float,
    modifier: Modifier = Modifier,
    gradientHeight: Dp = 380.dp,
    isActiveForStatusBar: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val view = LocalView.current
    val thresholdPx = with(LocalDensity.current) { 100.dp.toPx() }
    val isLightStatusBar by remember(thresholdPx) {
        derivedStateOf { scrollOffsetPx() >= thresholdPx }
    }

    if (!view.isInEditMode && isActiveForStatusBar) {
        LaunchedEffect(isActiveForStatusBar, isLightStatusBar) {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = isLightStatusBar
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FintechColors.Background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(gradientHeight)
                .graphicsLayer {
                    translationY = -scrollOffsetPx().coerceAtLeast(0f)
                }
                .background(
                    Brush.verticalGradient(
                        0.0f to FintechColors.BackgroundGradientStart,
                        0.55f to FintechColors.BackgroundGradientMiddle,
                        1.0f to FintechColors.Background
                    )
                )
        )

        content()
    }
}
