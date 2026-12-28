package app.wetty

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
internal fun WelcomeArtwork(playing: Boolean, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        SunriseArtwork(Modifier.matchParentSize(), artwork = R.drawable.sunrise_sky)
        WettyArtwork(
            R.drawable.wetty_hello, R.drawable.wetty_hello_static,
            Modifier.size(minOf(maxWidth, maxHeight) * .96f), active = playing
        )
    }
}
