package app.wetty

import android.animation.ValueAnimator
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
internal fun TodayWetty(canBlink: Boolean, viewport: LayoutBoundsHolder, modifier: Modifier) {
    val resources = LocalResources.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var visible by remember { mutableStateOf(false) }
    var played by rememberSaveable { mutableStateOf(false) }
    var animation by remember { mutableStateOf<AnimatedImageDrawable?>(null) }

    LaunchedEffect(canBlink, visible, lifecycle, resources) {
        if (!canBlink || !visible || played) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (played) return@repeatOnLifecycle
            delay(650)
            if (!ValueAnimator.areAnimatorsEnabled()) return@repeatOnLifecycle
            val clip = withContext(Dispatchers.IO) {
                try {
                    ImageDecoder.decodeDrawable(
                        ImageDecoder.createSource(resources, R.drawable.wetty_today_blink)
                    ) as? AnimatedImageDrawable
                } catch (_: IOException) {
                    null
                }
            } ?: return@repeatOnLifecycle
            if (!ValueAnimator.areAnimatorsEnabled()) return@repeatOnLifecycle

            played = true
            animation = clip
            try {
                snapshotFlow { animation }.first { it !== clip }
            } finally {
                clip.stop()
                animation = null
            }
        }
    }

    Box(modifier.onVisibilityChanged(viewportBounds = viewport) { visible = it }) {
        val clip = animation.takeIf { canBlink && visible }
        if (clip == null) {
            Image(painterResource(R.drawable.wetty_today_blink_idle), null, Modifier.matchParentSize())
        } else {
            AndroidView(
                factory = { context ->
                    ImageView(context).apply {
                        importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        clip.repeatCount = 0
                        clip.registerAnimationCallback(object : Animatable2.AnimationCallback() {
                            override fun onAnimationEnd(drawable: Drawable) {
                                if (animation === drawable) animation = null
                            }
                        })
                        setImageDrawable(clip)
                        clip.start()
                    }
                },
                onRelease = {
                    clip.stop()
                    it.setImageDrawable(null)
                },
                modifier = Modifier.matchParentSize()
            )
        }
    }
}
