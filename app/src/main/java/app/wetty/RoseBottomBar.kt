package app.wetty

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class MainTab(val label: String, val icon: Int, val activeIcon: Int) {
    Today("Сегодня", R.drawable.ic_tab_today, R.drawable.ic_tab_today_active),
    Calendar("Календарь", R.drawable.ic_tab_calendar, R.drawable.ic_tab_calendar_active),
    Analytics("Аналитика", R.drawable.ic_tab_analytics, R.drawable.ic_tab_analytics_active),
    ForYou("Для тебя", R.drawable.ic_tab_for_you, R.drawable.ic_tab_for_you_active)
}

@Composable
internal fun RoseBottomBar(
    selected: MainTab,
    adding: Boolean,
    enabled: Boolean,
    addEnabled: Boolean,
    onSelect: (MainTab) -> Unit,
    onAdd: () -> Unit
) {
    val palette = LocalWettyPalette.current
    val dockFill = Brush.verticalGradient(listOf(
        lerp(Color.White, palette.glassTint, .24f), palette.glassTint,
        lerp(Color.White, palette.glassTint, .72f)
    ))
    val activeFill = Brush.verticalGradient(listOf(
        lerp(Color.White, palette.swatch, .43f), lerp(Color.White, palette.swatch, .67f),
        lerp(Color.White, palette.swatch, .42f)
    ))
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp, top = 6.dp)
            .shadow(6.dp, Capsule, ambientColor = Plum, spotColor = Plum.copy(alpha = .24f))
            .background(dockFill, Capsule).border(1.5.dp, Color.White, Capsule)
            .padding(4.dp)
    ) {
        val compact = maxWidth < 335.dp
        val addSlot = if (compact) 52.dp else 62.dp
        // Let long labels shrink to the available tab width at large accessibility scales.
        val minLabelSize = with(LocalDensity.current) { minOf(9f, 10.dp.toSp().value).sp }
        val tabWidth = (maxWidth - addSlot) / MainTab.entries.size
        val offset by animateDpAsState(
            tabWidth * selected.ordinal + (if (selected.ordinal >= 2) addSlot else 0.dp),
            tween(durationMillis = 220, easing = FastOutSlowInEasing), label = "Активная вкладка"
        )
        val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
        val rotation by animateFloatAsState(
            if (adding) 45f else 0f, tween(if (adding) 180 else 140, easing = FastOutSlowInEasing), label = "Плюс"
        )

        Box(Modifier.matchParentSize().padding(vertical = 1.dp)) {
            Box(
                Modifier.align(Alignment.TopStart).width(tabWidth).fillMaxHeight().graphicsLayer {
                    translationX = offset.toPx() * direction
                }.padding(horizontal = 2.dp)
                    .background(activeFill, Capsule).border(1.dp, Color.White.copy(alpha = .6f), Capsule)
            )
        }
        Row(
            Modifier.fillMaxWidth().selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                if (tab == MainTab.Analytics) {
                    Box(Modifier.width(addSlot), contentAlignment = Alignment.Center) {
                        RoseControl(
                            Modifier.size(50.dp).semantics {
                                contentDescription = if (adding) "Закрыть добавление" else "Добавить"
                            },
                            enabled && addEnabled, onAdd
                        ) {
                            Canvas(Modifier.size(24.dp).graphicsLayer { rotationZ = rotation }) {
                                val stroke = 3.dp.toPx()
                                val inset = stroke
                                drawLine(Color.White, Offset(inset, center.y), Offset(size.width - inset, center.y),
                                    stroke, StrokeCap.Round)
                                drawLine(Color.White, Offset(center.x, inset), Offset(center.x, size.height - inset),
                                    stroke, StrokeCap.Round)
                            }
                        }
                    }
                }
                val isSelected = tab == selected
                val tint by animateColorAsState(
                    if (isSelected) Color(0xFFA91855) else Plum, tween(180), label = "Цвет вкладки"
                )
                Column(
                    Modifier.weight(1f).heightIn(min = 59.dp).clip(Capsule)
                        .selectable(isSelected, enabled, role = Role.Tab) { onSelect(tab) }
                        .padding(vertical = 5.dp, horizontal = 1.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(painterResource(if (isSelected) tab.activeIcon else tab.icon), null,
                        Modifier.size(22.dp), tint = tint)
                    Spacer(Modifier.height(2.dp))
                    BasicText(
                        tab.label,
                        style = TextStyle(
                            fontFamily = Nunito,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            lineHeight = 13.sp, color = tint, textAlign = TextAlign.Center
                        ),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = minLabelSize, maxFontSize = 11.sp)
                    )
                }
            }
        }
    }
}
