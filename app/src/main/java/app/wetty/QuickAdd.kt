package app.wetty

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

private val tileColors = mapOf(
    DiaryCategory.Symptoms to Color(0xFFA8EBDD),
    DiaryCategory.Mood to Color(0xFFFFDEA5),
    DiaryCategory.Intimacy to Color(0xFFFFB8D5),
    DiaryCategory.Medication to Color(0xFFC9CBF8),
    DiaryCategory.Metrics to Color(0xFFE0C0F5),
    DiaryCategory.Note to Color(0xFFFFCBBB)
)
@Composable
internal fun BoxScope.QuickAddHost(
    adding: Boolean,
    selected: LocalDate,
    enabled: Boolean,
    backgroundBlocked: Boolean,
    onClose: () -> Unit,
    onMark: () -> Unit,
    onCategory: (DiaryCategory) -> Unit,
    content: @Composable () -> Unit
) {
    val panel = remember { MutableTransitionState(false) }
    panel.targetState = adding
    // Keep the underlying player stopped through the exit, including a reversed entrance.
    val covered = backgroundBlocked || adding || panel.currentState || !panel.isIdle
    Box(Modifier.fillMaxSize().then(
        if (adding) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier
    )) {
        CompositionLocalProvider(LocalWettyMotion provides (LocalWettyMotion.current && !covered)) {
            content()
        }
    }

    val palette = LocalWettyPalette.current
    val gridColumns = if (LocalDensity.current.fontScale > 1.4f) 2 else 3
    AnimatedVisibility(visible = adding, enter = fadeIn(tween(150)), exit = fadeOut(tween(110))) {
        Box(
            Modifier.fillMaxSize().background(Plum.copy(alpha = .23f))
                .clickable(enabled = adding, onClickLabel = "Закрыть панель добавления", onClick = onClose)
        )
    }
    AnimatedVisibility(
        visibleState = panel,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = fadeIn(tween(160)) + slideInVertically(tween(210, easing = FastOutSlowInEasing)) { it / 9 },
        // Both exit layers use 12 frames at 15 ms. Keep the card mounted while they retreat.
        exit = fadeOut(tween(125, delayMillis = 115)) +
            slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { it / 11 }
    ) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 12.dp)
                .verticalScroll(rememberScrollState()).padding(bottom = 9.dp)
        ) {
            val shape = RoundedCornerShape(34.dp)
            Box(Modifier.fillMaxWidth()) {
                val peekSize = 106.dp
                val peek = Modifier.align(Alignment.TopEnd).padding(end = 26.dp).size(peekSize)
                var arrived by remember { mutableStateOf(false) }
                var departed by remember(adding) { mutableStateOf(false) }
                // Closing mid-entrance keeps the current frames under the panel fade.
                val playExit = remember(adding) { !adding && arrived }
                val layers = wettyClips(
                    if (playExit) !departed else !arrived,
                    if (playExit) R.drawable.wetty_peek_out_back else R.drawable.wetty_peek_in_back,
                    if (playExit) R.drawable.wetty_peek_out_front else R.drawable.wetty_peek_in_front,
                    displaySize = peekSize
                ) {
                    if (playExit) departed = true else arrived = true
                }
                val showPeek = layers.isNotEmpty() || (arrived && !departed) ||
                    !LocalWettyMotion.current || !android.animation.ValueAnimator.areAnimatorsEnabled()
                if (showPeek) WettyLayer(layers.getOrNull(0), R.drawable.wetty_peek_in_static_back, peek)
                Column(
                    Modifier.padding(top = 69.dp).fillMaxWidth()
                        .shadow(8.dp, shape, ambientColor = Berry, spotColor = Berry.copy(alpha = .40f))
                        .background(
                            Brush.verticalGradient(listOf(
                                lerp(Color.White, palette.glassTint, .56f), palette.glassTint,
                                lerp(Color.White, palette.glassTint, .62f)
                            )),
                            shape
                        )
                        .border(2.dp, Brush.linearGradient(listOf(Color.White, Color(0xFFEDD3FF), Color.White)), shape)
                        .padding(3.dp).border(.75.dp, Color.White.copy(alpha = .82f), RoundedCornerShape(31.dp))
                        .padding(horizontal = 12.dp, vertical = 13.dp)
                ) {
                    Column(Modifier.fillMaxWidth(.65f).padding(start = 8.dp, bottom = 10.dp)) {
                        Text(
                            "Добавить", Modifier.semantics { heading() }, color = Plum,
                            fontFamily = Nunito, fontWeight = FontWeight.Black,
                            fontSize = 25.sp, lineHeight = 28.sp
                        )
                        Text(
                            selected.format(fullDate), color = Plum, fontFamily = Nunito,
                            fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp
                        )
                    }
                    RoseControl(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        enabled = enabled && adding,
                        onClick = onMark
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(painterResource(R.drawable.quick_period), null, Modifier.size(29.dp))
                            Spacer(Modifier.width(10.dp))
                            Label("Месячные", 21, true, if (enabled && adding) Color.White else Plum)
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    tileColors.keys.chunked(gridColumns).forEachIndexed { index, row ->
                        if (index > 0) Spacer(Modifier.height(7.dp))
                        Row(
                            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            row.forEach { tile ->
                                DiaryTileButton(tile, enabled && adding, Modifier.weight(1f).fillMaxHeight()) { onCategory(tile) }
                            }
                        }
                    }
                }
                if (showPeek) WettyLayer(layers.getOrNull(1), R.drawable.wetty_peek_in_static_front, peek)
            }
        }
    }
}

@Composable
private fun DiaryTileButton(tile: DiaryCategory, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(21.dp)
    val tint = tileColors.getValue(tile)
    Column(
        modifier
            .heightIn(min = 66.dp)
            .shadow(4.dp, shape, clip = false, ambientColor = Berry, spotColor = Berry.copy(alpha = .30f))
            .background(Brush.verticalGradient(listOf(
                lerp(Color.White, tint, .18f), lerp(Color.White, tint, .78f),
                lerp(Color.White, tint, .56f)
            )), shape)
            .drawWithCache {
                val upper = Path().apply {
                    moveTo(size.width * .07f, size.height * .36f)
                    cubicTo(size.width * .07f, size.height * .12f, size.width * .14f, size.height * .08f,
                        size.width * .37f, size.height * .08f)
                    lineTo(size.width * .70f, size.height * .08f)
                }
                val lower = Path().apply {
                    moveTo(size.width * .93f, size.height * .64f)
                    cubicTo(size.width * .93f, size.height * .88f, size.width * .85f, size.height * .93f,
                        size.width * .66f, size.height * .93f)
                }
                val upperLight = Brush.linearGradient(
                    listOf(Color.White.copy(alpha = .95f), Color.White.copy(alpha = .08f)),
                    Offset(size.width * .08f, 0f), Offset(size.width * .70f, size.height * .12f)
                )
                val lowerLight = Brush.linearGradient(
                    listOf(Color.White.copy(alpha = .12f), Color.White.copy(alpha = .85f)),
                    Offset(size.width * .66f, size.height), Offset(size.width, size.height * .64f)
                )
                onDrawBehind {
                    drawPath(upper, upperLight, style = Stroke(2.dp.toPx()))
                    drawPath(lower, lowerLight, style = Stroke(1.25.dp.toPx()))
                }
            }
            .border(
                1.5.dp, Brush.linearGradient(listOf(Color.White, Color.White.copy(alpha = .48f), Color.White)),
                shape
            )
            .clip(shape).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(painterResource(tile.icon), null, Modifier.size(34.dp))
        Text(
            tile.title, color = Plum, fontFamily = Nunito, fontWeight = FontWeight.Bold,
            fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.sp, textAlign = TextAlign.Center
        )
    }
}
