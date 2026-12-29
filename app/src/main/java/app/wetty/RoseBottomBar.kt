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
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val activeFill = Brush.verticalGradient(listOf(
        lerp(Color.White, palette.swatch, .43f), lerp(Color.White, palette.swatch, .67f),
        lerp(Color.White, palette.swatch, .42f)
    ))
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp, top = 6.dp)
            .shadow(9.dp, Capsule, clip = false, ambientColor = palette.swatch, spotColor = Berry.copy(.42f))
            .dockGlass(palette)
            .padding(4.dp)
    ) {
        val compact = maxWidth < 335.dp
        val addSlot = if (compact) 52.dp else 62.dp
        val tabWidth = (maxWidth - addSlot) / MainTab.entries.size
        val labelStyle = TextStyle(
            fontFamily = Nunito, fontWeight = FontWeight.Bold,
            fontSize = 11.sp, lineHeight = 14.sp, textAlign = TextAlign.Center
        )
        val availableLabelWidth = with(density) { (tabWidth - 8.dp).toPx() }
        val showAllLabels = MainTab.entries.all {
            textMeasurer.measure(it.label, labelStyle, softWrap = false).size.width <= availableLabelWidth
        }
        val destination = tabWidth * selected.ordinal + (if (selected.ordinal >= 2) addSlot else 0.dp)
        val offset by animateDpAsState(
            destination,
            tween(durationMillis = 220, easing = FastOutSlowInEasing), label = "Активная вкладка"
        )
        val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
        val rotation by animateFloatAsState(
            if (adding) 45f else 0f, tween(if (adding) 180 else 140, easing = FastOutSlowInEasing), label = "Плюс"
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                Box(Modifier.matchParentSize().padding(vertical = 1.dp)) {
                    Box(
                        Modifier.align(Alignment.TopStart).width(tabWidth).fillMaxHeight().graphicsLayer {
                            translationX = offset.toPx() * direction
                            val remaining = kotlin.math.abs((destination - offset).toPx()) / size.width
                            scaleX = 1f + .06f * remaining.coerceIn(0f, 1f)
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
                        RoseTab(
                            tab, tab == selected, enabled, showAllLabels, labelStyle,
                            Modifier.weight(1f), onSelect
                        )
                    }
                }
            }
            if (!showAllLabels) {
                BasicText(
                    selected.label,
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).clearAndSetSemantics {},
                    style = labelStyle.copy(fontSize = 12.sp, lineHeight = 16.sp, color = Plum)
                )
            }
        }
    }
}

@Composable
private fun RoseTab(
    tab: MainTab,
    isSelected: Boolean,
    enabled: Boolean,
    showAllLabels: Boolean,
    labelStyle: TextStyle,
    modifier: Modifier,
    onSelect: (MainTab) -> Unit
) {
    val tint by animateColorAsState(
        if (isSelected) Color(0xFFA91855) else Plum, tween(180), label = "Цвет вкладки"
    )
    Column(
        modifier.heightIn(min = 59.dp)
            .selectable(isSelected, enabled, role = Role.Tab) { onSelect(tab) }
            .semantics { contentDescription = tab.label }
            .padding(vertical = 5.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(painterResource(if (isSelected) tab.activeIcon else tab.icon), null,
            Modifier.size(22.dp), tint = tint)
        if (showAllLabels) {
            Spacer(Modifier.height(2.dp))
            BasicText(
                tab.label, Modifier.clearAndSetSemantics {},
                style = labelStyle.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = tint
                ),
                maxLines = 1
            )
        }
    }
}

// Keep the middle opaque so scrolling text never shows through the navigation labels.
private fun Modifier.dockGlass(palette: WettyPalette) = drawWithCache {
    val tint = palette.glassTint
    val body = Brush.verticalGradient(
        0f to Color.White, .12f to lerp(Color.White, tint, .58f),
        .58f to tint, .90f to lerp(Color.White, tint, .62f), 1f to palette.swatch
    )
    val rim = Brush.linearGradient(
        0f to Color.White, .08f to Color(0xFFFF9BD8), .19f to Color.White,
        .46f to tint, .65f to Color.White, .92f to Color(0xFFC9CBFF), 1f to Color.White
    )
    val radius = size.height / 2
    val bevel = 3.dp.toPx()
    val inset = Offset(bevel, bevel)
    val inner = Size(size.width - 2 * bevel, size.height - 2 * bevel)
    val glint = Brush.radialGradient(
        listOf(Color.White, Color.Transparent),
        center = Offset(radius * .64f, radius * .2f), radius = radius * 1.5f
    )
    val line = Stroke(1.dp.toPx())
    onDrawBehind {
        drawRoundRect(rim, cornerRadius = CornerRadius(radius))
        drawRoundRect(body, inset, inner, CornerRadius(radius - bevel))
        drawRoundRect(glint, cornerRadius = CornerRadius(radius))
        drawRoundRect(Color.White, cornerRadius = CornerRadius(radius), style = line)
    }
}
