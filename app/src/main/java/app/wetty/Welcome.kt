package app.wetty

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun Welcome(playing: Boolean, onRestore: () -> Unit, onContinue: () -> Unit) {
    BoxWithConstraints(Modifier.widthIn(max = 520.dp).fillMaxSize()) {
        // Keep both entry actions in reach when the welcome copy takes more lines.
        val fontRoom = 300.dp * (LocalDensity.current.fontScale - 1f).coerceIn(0f, .5f)
        val heroHeight = maxOf(maxHeight * .35f, maxHeight * .535f - fontRoom)
        val artworkHeight = minOf(maxWidth * .96f, heroHeight)
        val buttonHeight = maxOf(60.dp, maxWidth * .151f)
        val buttonTop = (maxHeight * .847f - buttonHeight / 2 - fontRoom).coerceAtLeast(0.dp)
        val privacyGap = maxHeight * .035f

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = buttonTop).padding(bottom = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.fillMaxWidth().heightIn(min = heroHeight)) {
                    WelcomeArtwork(
                        playing,
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(artworkHeight)
                    )
                    Box(Modifier.align(Alignment.TopCenter).padding(bottom = 8.dp)) {
                        Label("Wetty", 37)
                    }
                }
                Box(Modifier.padding(start = 16.dp, top = 7.dp, end = 16.dp).semantics { heading() }) {
                    Label("Привет, я Ветти!", 39)
                }
                Box(Modifier.fillMaxWidth(.75f).widthIn(max = 330.dp).padding(top = 9.dp)) {
                    Label("Помогу следить за циклом и замечать, как меняется самочувствие.", 22, true)
                }
            }

            RoseButton(
                "Давай познакомимся",
                Modifier.fillMaxWidth(.86f).heightIn(min = buttonHeight),
                trailingIcon = {
                    Icon(painterResource(R.drawable.ic_welcome_arrow), null, Modifier.size(24.dp), tint = Color.White)
                },
                onClick = onContinue
            )
            TextButton(onClick = onRestore, modifier = Modifier.padding(top = 4.dp)) {
                Label("Восстановить из копии", 16, true, Berry)
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, top = privacyGap / 2,
                    end = 24.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(painterResource(R.drawable.ic_welcome_lock), null, Modifier.size(21.dp), tint = Plum)
                Spacer(Modifier.width(10.dp))
                Label("Данные хранятся на телефоне", 15)
            }
        }
    }
}


@Composable
internal fun SunriseArtwork(modifier: Modifier, artwork: Int = R.drawable.sunrise) {
    Image(
        painterResource(artwork), null,
        modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val fade = Brush.verticalGradient(
                    0f to Color.Transparent, .14f to Color.Black, .83f to Color.Black, 1f to Color.Transparent
                )
                onDrawWithContent {
                    drawContent()
                    drawRect(fade, blendMode = BlendMode.DstIn)
                }
            },
        contentScale = ContentScale.Crop
    )
}
