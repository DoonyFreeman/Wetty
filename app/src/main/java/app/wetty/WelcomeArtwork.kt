package app.wetty

import android.animation.ValueAnimator
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
internal fun WelcomeArtwork(playing: Boolean, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        SunriseArtwork(Modifier.matchParentSize(), artwork = R.drawable.sunrise_sky)
        Box(Modifier.size(minOf(maxWidth, maxHeight) * .96f)) {
            if (playing && ValueAnimator.areAnimatorsEnabled()) {
                WelcomeAnimation(Modifier.matchParentSize())
            } else {
                Image(painterResource(R.drawable.wetty_idle), null, Modifier.matchParentSize())
            }
        }
    }
}

@Composable
private fun WelcomeAnimation(modifier: Modifier) {
    val resources = LocalContext.current.resources
    val lifecycle = (LocalActivity.current as MainActivity).lifecycle
    var drawable by remember { mutableStateOf<AnimatedImageDrawable?>(null) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(resources) {
        drawable = withContext(Dispatchers.IO) {
            try {
                ImageDecoder.decodeDrawable(
                    ImageDecoder.createSource(resources, R.drawable.wetty_hello)
                ) as? AnimatedImageDrawable
            } catch (_: IOException) {
                null
            }
        }
    }

    val animation = drawable
    if (animation == null || finished) {
        Image(painterResource(R.drawable.wetty_idle), null, modifier)
        return
    }
    AndroidView(
        factory = { context ->
            ImageView(context).apply {
                importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageDrawable(animation)
            }
        },
        onRelease = { it.setImageDrawable(null) },
        modifier = modifier
    )
    DisposableEffect(animation, lifecycle) {
        var visible = true
        val callback = object : Animatable2.AnimationCallback() {
            override fun onAnimationEnd(drawable: Drawable) {
                if (visible) finished = true
            }
        }
        animation.repeatCount = 0
        animation.registerAnimationCallback(callback)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (ValueAnimator.areAnimatorsEnabled()) animation.start() else finished = true
                }
                Lifecycle.Event.ON_PAUSE -> {
                    animation.stop()
                    finished = true
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            visible = false
            lifecycle.removeObserver(observer)
            // Android can already have posted a callback that reads the drawable's callback list.
            // Keep the callback with this disposable drawable until it is collected.
            animation.stop()
        }
    }
}
