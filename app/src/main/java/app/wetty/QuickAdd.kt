package app.wetty

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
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
internal fun BoxScope.QuickAddOverlay(
    adding: Boolean,
    selected: LocalDate,
    enabled: Boolean,
    onClose: () -> Unit,
    onMark: () -> Unit,
    onCategory: (DiaryCategory) -> Unit
) {
    val palette = LocalWettyPalette.current
    AnimatedVisibility(visible = adding, enter = fadeIn(tween(150)), exit = fadeOut(tween(110))) {
        Box(
            Modifier.fillMaxSize().background(Plum.copy(alpha = .14f))
                .clickable(enabled = adding, onClickLabel = "Закрыть панель добавления", onClick = onClose)
        )
    }
    AnimatedVisibility(
        visible = adding,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = fadeIn(tween(160)) + slideInVertically(tween(210, easing = FastOutSlowInEasing)) { it / 9 },
        exit = fadeOut(tween(110)) + slideOutVertically(tween(145, easing = FastOutSlowInEasing)) { it / 11 }
    ) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 12.dp)
                .verticalScroll(rememberScrollState()).padding(bottom = 5.dp)
        ) {
            val shape = RoundedCornerShape(34.dp)
            Box(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(top = 62.dp).fillMaxWidth()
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
                    tileColors.keys.chunked(3).forEachIndexed { index, row ->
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
                Image(
                    painterResource(R.drawable.wetty_peek), null,
                    Modifier.align(Alignment.TopEnd).padding(end = 34.dp).size(width = 97.dp, height = 72.dp),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}

@Composable
private fun DiaryTileButton(tile: DiaryCategory, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .heightIn(min = 61.dp)
            .shadow(3.dp, shape, ambientColor = Berry, spotColor = Berry.copy(alpha = .28f))
            .background(Brush.verticalGradient(listOf(
                lerp(Color.White, tileColors.getValue(tile), .32f),
                lerp(Color.White, tileColors.getValue(tile), .70f)
            )), shape)
            .border(
                1.5.dp, Brush.linearGradient(listOf(Color.White, Color.White.copy(alpha = .52f), Color.White)),
                shape
            )
            .clip(shape).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(painterResource(tile.icon), null, Modifier.size(27.dp))
        Text(
            tile.title, color = Plum, fontFamily = Nunito, fontWeight = FontWeight.Bold,
            fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.sp, textAlign = TextAlign.Center
        )
    }
}
