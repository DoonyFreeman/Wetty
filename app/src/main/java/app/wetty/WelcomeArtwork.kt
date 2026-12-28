package app.wetty

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

@Composable
internal fun WelcomeArtwork(playing: Boolean, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        SunriseArtwork(Modifier.matchParentSize(), artwork = R.drawable.sunrise_sky)
        val side = minOf(maxWidth, maxHeight)
        Box(Modifier.size(side), contentAlignment = Alignment.Center) {
            // Keep the original painted cloud below the animated portrait.
            Image(
                painterResource(R.drawable.sunrise), null,
                Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val mask = Brush.verticalGradient(
                            .62f to Color.Transparent, .74f to Color.Black, .91f to Color.Black, 1f to Color.Transparent
                        )
                        val edgeFade = Brush.horizontalGradient(
                            0f to Color.Transparent, .14f to Color.Black, .86f to Color.Black, 1f to Color.Transparent
                        )
                        val centerMask = Brush.radialGradient(
                            .86f to Color.Transparent, 1f to Color.Black,
                            center = androidx.compose.ui.geometry.Offset(size.width * .5f, size.height * .51f),
                            radius = size.width * .278f
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(mask, blendMode = BlendMode.DstIn)
                            drawRect(edgeFade, blendMode = BlendMode.DstIn)
                            drawRect(centerMask, blendMode = BlendMode.DstIn)
                        }
                    }, contentScale = ContentScale.FillBounds
            )
            WettyArtwork(
                R.drawable.wetty_hello, R.drawable.wetty_hello_static,
                Modifier.size(side * .86f).offset(y = -side * .045f)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val fade = Brush.verticalGradient(.841f to Color.Black, .89f to Color.Transparent)
                        onDrawWithContent {
                            drawContent()
                            drawRect(fade, blendMode = BlendMode.DstIn)
                        }
                    }, active = playing
            )
        }
    }
}
