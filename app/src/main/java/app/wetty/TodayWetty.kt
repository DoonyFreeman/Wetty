package app.wetty

import android.animation.ValueAnimator
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.io.IOException

internal val LocalWettyMotion = staticCompositionLocalOf { true }

@Composable
internal fun TodayWetty(
    canBlink: Boolean, viewport: LayoutBoundsHolder, modifier: Modifier,
    reaction: Int? = null, onReactionEnd: () -> Unit = {}
) {
    var visible by remember { mutableStateOf(false) }
    var played by rememberSaveable { mutableStateOf(false) }
    val breathing = played && reaction == null
    WettyArtwork(
        reaction ?: if (breathing) R.drawable.wetty_breathe else R.drawable.wetty_blink,
        R.drawable.wetty_blink_static,
        modifier.onVisibilityChanged(viewportBounds = viewport) { visible = it },
        active = canBlink && visible && (!played || reaction != R.drawable.wetty_wink),
        loop = breathing,
        delayMs = if (!played && reaction == null) 650 else 0,
        onFinished = {
            played = true
            onReactionEnd()
        }
    )
}

@Composable
internal fun WettyArtwork(
    motion: Int, still: Int, modifier: Modifier,
    active: Boolean = true, entry: Int = still, loop: Boolean = false,
    delayMs: Long = 0, onFinished: () -> Unit = {}
) {
    val finished by rememberUpdatedState(onFinished)
    key(motion, active) {
        var done by remember { mutableStateOf(false) }
        val clips = wettyClips(active && !done, motion, loop = loop, delayMs = delayMs) {
            done = true
            finished()
        }
        WettyLayer(clips.firstOrNull(), if (done || !active || !LocalWettyMotion.current) still else entry, modifier)
    }
}

// Decode all layers before mounting them together, so both paws follow the same frame.
@Composable
internal fun wettyClips(
    active: Boolean, vararg resourceIds: Int, loop: Boolean = false, delayMs: Long = 0,
    onFinished: () -> Unit = {}
): List<AnimatedImageDrawable> {
    val resources = LocalResources.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val enabled = LocalWettyMotion.current && active
    val finish by rememberUpdatedState(onFinished)
    val ids = resourceIds.toList()
    var clips by remember(ids, enabled) { mutableStateOf(emptyList<AnimatedImageDrawable>()) }
    LaunchedEffect(enabled, ids, lifecycle, resources) {
        if (!enabled) return@LaunchedEffect
        val scale = coroutineContext[MotionDurationScale]
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow { (scale?.scaleFactor ?: 1f) > 0f }.collectLatest { moving ->
                if (!moving || !ValueAnimator.areAnimatorsEnabled()) {
                    if (!loop) finish()
                    return@collectLatest
                }
                delay(delayMs)
                val decoded = withContext(Dispatchers.IO) {
                    try {
                        ids.mapNotNull { id ->
                            ImageDecoder.decodeDrawable(ImageDecoder.createSource(resources, id)) as? AnimatedImageDrawable
                        }
                    } catch (_: IOException) {
                        emptyList()
                    }
                }
                if (decoded.size != ids.size) {
                    if (!loop) finish()
                    return@collectLatest
                }
                decoded.forEach { it.repeatCount = if (loop) AnimatedImageDrawable.REPEAT_INFINITE else 0 }
                if (!loop) decoded.first().registerAnimationCallback(object : Animatable2.AnimationCallback() {
                    override fun onAnimationEnd(drawable: Drawable) {
                        if (clips === decoded) finish()
                    }
                })
                clips = decoded
                try {
                    awaitCancellation()
                } finally {
                    clips = emptyList()
                    decoded.forEach { it.stop() }
                }
            }
        }
    }
    LaunchedEffect(clips) {
        clips.forEach { it.start() }
    }
    return clips
}

@Composable
internal fun WettyLayer(clip: AnimatedImageDrawable?, still: Int, modifier: Modifier) {
    if (clip == null) {
        Image(painterResource(still), null, modifier)
    } else {
        key(clip) {
            AndroidView(
                factory = { context ->
                    ImageView(context).apply {
                        importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageDrawable(clip)
                    }
                },
                onRelease = { it.setImageDrawable(null) },
                modifier = modifier
            )
        }
    }
}
