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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

private enum class DiaryTile(val title: String, val icon: Int, val tint: Color) {
    Symptoms("Симптомы", R.drawable.quick_symptoms, Color(0xFFA8EBDD)),
    Mood("Настроение", R.drawable.quick_mood, Color(0xFFFFDEA5)),
    Intimacy("Близость", R.drawable.quick_intimacy, Color(0xFFFFB8D5)),
    Medication("Лекарства", R.drawable.quick_medication, Color(0xFFC9CBF8)),
    Metrics("Показатели", R.drawable.quick_metrics, Color(0xFFE0C0F5)),
    Note("Заметка", R.drawable.quick_note, Color(0xFFFFCBBB))
}

@Composable
internal fun BoxScope.QuickAddOverlay(
    adding: Boolean,
    selected: LocalDate,
    enabled: Boolean,
    onClose: () -> Unit,
    onMark: () -> Unit
) {
    AnimatedVisibility(visible = adding, enter = fadeIn(tween(160)), exit = fadeOut(tween(130))) {
        Box(
            Modifier.fillMaxSize().background(Color(0xFFC44C80).copy(alpha = .21f))
                .clickable(onClickLabel = "Закрыть панель добавления", onClick = onClose)
        )
    }
    AnimatedVisibility(
        visible = adding,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = fadeIn(tween(180)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 5 },
        exit = fadeOut(tween(140)) + slideOutVertically(tween(170)) { it / 6 }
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
                            Brush.verticalGradient(listOf(Color(0xFFFCE4EF), Color(0xFFFAD1E5), Color(0xFFFEE6F2))),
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
                    DiaryTile.entries.chunked(3).forEachIndexed { index, row ->
                        if (index > 0) Spacer(Modifier.height(7.dp))
                        Row(
                            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            row.forEach { tile ->
                                DiaryTilePreview(tile, Modifier.weight(1f).fillMaxHeight())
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
private fun DiaryTilePreview(tile: DiaryTile, modifier: Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .semantics(mergeDescendants = true) {
                role = Role.Button
                disabled()
                stateDescription = "Запись появится в дневнике"
            }
            .heightIn(min = 61.dp)
            .shadow(3.dp, shape, ambientColor = Berry, spotColor = Berry.copy(alpha = .28f))
            .background(Brush.verticalGradient(listOf(Color.White, tile.tint, Color(0xFFFFE6F1))), shape)
            .border(
                1.5.dp, Brush.linearGradient(listOf(Color.White, Color.White.copy(alpha = .52f), Color.White)),
                shape
            )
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
