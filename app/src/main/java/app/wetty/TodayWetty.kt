package app.wetty

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutBoundsHolder

@Composable
internal fun TodayWetty(
    canBlink: Boolean, viewport: LayoutBoundsHolder, modifier: Modifier,
    reaction: Int? = null, onReactionEnd: () -> Unit = {}
) {
    var played by rememberSaveable { mutableStateOf(false) }
    val breathing = played && reaction == null
    WettyArtwork(
        reaction ?: if (breathing) R.drawable.wetty_breathe else R.drawable.wetty_blink,
        R.drawable.wetty_blink_static,
        modifier, viewport = viewport,
        active = canBlink && (!played || reaction != R.drawable.wetty_wink),
        loop = breathing,
        delayMs = if (!played && reaction == null) 650 else 0,
        onFinished = {
            played = true
            onReactionEnd()
        }
    )
}
