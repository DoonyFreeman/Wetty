package app.wetty

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

internal data class ScreenPosition(val tab: MainTab, val settings: SettingsPage?, val diary: Boolean) {
    private val depth get() = when {
        diary -> 3
        settings == null -> 0
        settings == SettingsPage.Groups -> 1
        else -> 2
    }

    fun directionFrom(previous: ScreenPosition): Int =
        depth.compareTo(previous.depth).takeIf { it != 0 } ?: tab.ordinal.compareTo(previous.tab.ordinal)
}

private class LastScreen(var position: ScreenPosition)

@Composable
internal fun Modifier.screenEntrance(position: ScreenPosition): Modifier {
    // Animate only the incoming layer. An outgoing composition would keep BackHandlers
    // and diary observers alive and could register the same SaveableStateProvider twice.
    val last = remember { LastScreen(position) }
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]
    val offset = remember(position) {
        Animatable(position.directionFrom(last.position).toFloat())
    }
    SideEffect { last.position = position }
    LaunchedEffect(offset) {
        if (offset.value != 0f) offset.animateTo(0f, tween(170, easing = LinearOutSlowInEasing))
    }
    val sign = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    return graphicsLayer {
        val displacement = if (scale?.scaleFactor == 0f) 0f else offset.value
        translationX = sign * 12.dp.toPx() * displacement
        alpha = 1f - .32f * kotlin.math.abs(displacement)
    }
}

// Keep scroll state and input owners in place when only the displayed content changes.
@Composable
internal fun Modifier.contentEntrance(key: Any): Modifier {
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]
    var mounted by remember { mutableStateOf(false) }
    val progress = remember(key) { Animatable(if (mounted) 0f else 1f) }
    SideEffect { mounted = true }
    LaunchedEffect(progress) {
        if (progress.value < 1f) progress.animateTo(1f, tween(190, easing = LinearOutSlowInEasing))
    }
    return graphicsLayer {
        val remaining = if (scale?.scaleFactor == 0f) 0f else 1f - progress.value
        translationY = 7.dp.toPx() * remaining
        alpha = 1f - .44f * remaining
    }
}

internal fun Modifier.roseResize() = animateContentSize(tween(210))

@Composable
internal fun Modifier.disclosureArrow(expanded: Boolean): Modifier {
    val angle = animateFloatAsState(if (expanded) -90f else 90f, tween(170), label = "Раскрытие")
    return graphicsLayer { rotationZ = angle.value }
}
