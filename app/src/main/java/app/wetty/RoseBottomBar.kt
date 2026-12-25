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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class MainTab(val label: String, val icon: Int) {
    Today("Сегодня", R.drawable.ic_tab_today),
    Calendar("Календарь", R.drawable.ic_tab_calendar),
    Analytics("Аналитика", R.drawable.ic_tab_analytics),
    ForYou("Для тебя", R.drawable.ic_tab_for_you)
}

private val dockFill = Brush.verticalGradient(
    0f to Color(0xFFFFF8FA), .24f to Color(0xFFFCE5F0), .72f to Color(0xFFFBD7EA), 1f to Color(0xFFFFE9F1)
)
private val dockRim = Brush.linearGradient(listOf(
    Color.White, Color(0xFFF5CEFF), Color(0xFFFFFAFE), Color(0xFFE6D9FF), Color.White
))
private val activeFill = Brush.verticalGradient(listOf(Color(0xFFFFC4DC), Color(0xFFF9A8CB), Color(0xFFFFCDE2)))

@Composable
internal fun RoseBottomBar(
    selected: MainTab,
    adding: Boolean,
    enabled: Boolean,
    addEnabled: Boolean,
    onSelect: (MainTab) -> Unit,
    onAdd: () -> Unit
) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp, top = 6.dp)
            .shadow(7.dp, Capsule, ambientColor = Berry, spotColor = Berry.copy(alpha = .44f))
            .background(dockFill, Capsule).border(2.dp, dockRim, Capsule)
            .padding(3.dp).border(.75.dp, Color.White.copy(alpha = .86f), Capsule)
            .padding(3.dp)
    ) {
        val compact = maxWidth < 335.dp
        val addSlot = if (compact) 52.dp else 62.dp
        val tabWidth = (maxWidth - addSlot) / MainTab.entries.size
        val offset by animateDpAsState(
            tabWidth * selected.ordinal + (if (selected.ordinal >= 2) addSlot else 0.dp),
            tween(durationMillis = 270, easing = FastOutSlowInEasing), label = "Активная вкладка"
        )
        val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
        val rotation by animateFloatAsState(
            if (adding) 45f else 0f, tween(180, easing = FastOutSlowInEasing), label = "Плюс"
        )

        Box(Modifier.matchParentSize().padding(vertical = 1.dp)) {
            Box(
                Modifier.align(Alignment.TopStart).width(tabWidth).fillMaxHeight().graphicsLayer {
                    translationX = offset.toPx() * direction
                }.padding(horizontal = 2.dp)
                    .background(activeFill, Capsule).border(1.dp, Color(0xFFFED9EB), Capsule)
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
                    Icon(painterResource(tab.icon), null, Modifier.size(22.dp), tint = tint)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        tab.label,
                        fontFamily = Nunito, fontWeight = FontWeight.Bold,
                        fontSize = if (compact) 9.sp else 11.sp,
                        lineHeight = 13.sp, letterSpacing = 0.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = tint, textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
