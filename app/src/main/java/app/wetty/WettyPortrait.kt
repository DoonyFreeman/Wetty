package app.wetty

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.currentCoroutineContext

@Composable
internal fun WettyPortrait(animate: Boolean, modifier: Modifier = Modifier) {
    val stretch = remember { Animatable(0f) }
    LaunchedEffect(animate) {
        stretch.snapTo(0f)
        if (animate && currentCoroutineContext()[MotionDurationScale]?.scaleFactor != 0f) {
            stretch.animateTo(.045f, tween(240, easing = FastOutSlowInEasing))
            stretch.animateTo(-.018f, tween(230, easing = FastOutSlowInEasing))
            stretch.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
        }
    }
    Image(
        painterResource(R.drawable.wetty_today), null,
        modifier.graphicsLayer {
            val amount = if (animate) stretch.value else 0f
            transformOrigin = TransformOrigin(.5f, .83f)
            scaleX = 1f - amount * .45f
            scaleY = 1f + amount
        }
    )
}
