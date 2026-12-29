package app.wetty

import android.animation.ValueAnimator
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.asComposeColorFilter
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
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

internal val LocalWettyMotion = compositionLocalOf { true }

@Composable
internal fun WettyArtwork(
    motion: Int, still: Int, modifier: Modifier = Modifier,
    active: Boolean = true, entry: Int = still, loop: Boolean = false,
    delayMs: Long = 0, displaySize: Dp? = null, viewport: LayoutBoundsHolder? = null,
    onFinished: () -> Unit = {}
) {
    val finished by rememberUpdatedState(onFinished)
    var visible by remember(viewport) { mutableStateOf(viewport == null) }
    val sized = if (displaySize == null) modifier else modifier.size(displaySize)
    val bounds = if (viewport == null) sized else sized.onVisibilityChanged(viewportBounds = viewport) { visible = it }
    key(motion, active) {
        var done by remember { mutableStateOf(false) }
        val clips = wettyClips(active && visible && !done, motion, loop = loop, delayMs = delayMs, displaySize = displaySize) {
            done = true
            finished()
        }
        val fallback = if (done || !active || !LocalWettyMotion.current) still else entry
        WettyLayer(clips.firstOrNull(), fallback, bounds)
    }
}

// Decode all layers before mounting them together, so both paws follow the same frame.
@Composable
internal fun wettyClips(
    active: Boolean, vararg resourceIds: Int, loop: Boolean = false, delayMs: Long = 0,
    displaySize: Dp? = null, onFinished: () -> Unit = {}
): List<AnimatedImageDrawable> {
    val target = with(LocalDensity.current) { displaySize?.roundToPx() }
    val resources = LocalResources.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val enabled = LocalWettyMotion.current && active
    val finish by rememberUpdatedState(onFinished)
    val ids = resourceIds.toList()
    var clips by remember(ids, enabled, target, loop, delayMs, lifecycle, resources) { mutableStateOf(emptyList<AnimatedImageDrawable>()) }
    LaunchedEffect(ids, enabled, target, loop, delayMs, lifecycle, resources) {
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
                            ImageDecoder.decodeDrawable(ImageDecoder.createSource(resources, id)) { decoder, info, _ ->
                                // Both peek layers use the same square canvas. Never upscale the source.
                                val size = info.size
                                if (target != null && target in 1 until size.width && size.width == size.height) {
                                    decoder.setTargetSize(target, target)
                                }
                            } as? AnimatedImageDrawable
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
                val completion = if (loop) null else ClipCompletion { finish() }
                if (completion != null) decoded.first().registerAnimationCallback(completion)
                clips = decoded
                try {
                    awaitCancellation()
                } finally {
                    clips = emptyList()
                    completion?.detach()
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

// Android may still iterate the callback list in a queued start/end message.
// Clearing that list can crash the main thread. Release only our reference to the UI.
private class ClipCompletion(private var finish: (() -> Unit)?) : Animatable2.AnimationCallback() {
    override fun onAnimationEnd(drawable: Drawable) {
        val action = finish
        detach()
        action?.invoke()
    }

    fun detach() {
        finish = null
    }
}

// Grade the still and the animated drawable identically. Keep alpha and the dark facial details.
private val wettyLight = ColorMatrixColorFilter(floatArrayOf(
    1.24f, -.06f, -.03f, 0f, -8f,
    -.10f, 1.23f, -.04f, 0f, -11f,
    -.04f, -.04f, 1.23f, 0f, -10f,
    0f, 0f, 0f, 1f, 0f
))
internal val wettyStillLight = wettyLight.asComposeColorFilter()

@Composable
internal fun WettyLayer(clip: AnimatedImageDrawable?, still: Int, modifier: Modifier) {
    if (clip == null) {
        Image(painterResource(still), null, modifier, colorFilter = wettyStillLight)
    } else {
        key(clip) {
            AndroidView(
                factory = { context ->
                    ImageView(context).apply {
                        importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        colorFilter = wettyLight
                        setImageDrawable(clip)
                    }
                },
                onRelease = { it.setImageDrawable(null) },
                modifier = modifier
            )
        }
    }
}
