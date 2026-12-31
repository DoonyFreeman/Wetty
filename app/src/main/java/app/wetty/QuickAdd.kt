package app.wetty

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

@Composable
internal fun BoxScope.QuickAddHost(
    adding: Boolean,
    selected: LocalDate,
    today: LocalDate,
    store: ProfileStore,
    diary: DiaryViewModel,
    enabled: Boolean,
    backgroundBlocked: Boolean,
    onClose: () -> Unit,
    periods: List<Period>,
    onPeriodChange: (Period?, Period?, () -> Unit, () -> Unit) -> Unit,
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
    AnimatedVisibility(visible = adding, enter = fadeIn(tween(150)), exit = fadeOut(tween(110))) {
        Box(
            Modifier.fillMaxSize().background(Plum.copy(alpha = .23f))
                .clickable(enabled = enabled && adding, onClickLabel = "Закрыть панель добавления", onClick = onClose)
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
        // Keep the outgoing content stable while the panel and Wetty retreat.
        var outgoing by remember { mutableStateOf<DiaryViewModel.QuickDraft?>(null) }
        val draft = if (adding) diary.quickDraft?.takeIf { it.date == selected } else outgoing
        var outgoingPeriod by remember { mutableStateOf<DiaryViewModel.QuickPeriod?>(null) }
        val period = if (adding) diary.quickPeriod else outgoingPeriod
        var outgoingSettings by remember { mutableStateOf(false) }
        val configuring = if (adding) diary.configuring else outgoingSettings
        SideEffect {
            outgoing = draft
            outgoingPeriod = period
            outgoingSettings = configuring
        }
        val title = when {
            configuring -> "Настройка плиток"
            period != null -> QuickItem.Period.title
            else -> draft?.category?.title ?: "Быстрые отметки"
        }
        val scroll = key(title) { rememberScrollState() }
        val threshold = with(LocalDensity.current) { 64.dp.toPx() }
        var pull by remember(title) { mutableFloatStateOf(0f) }
        LaunchedEffect(adding) { if (adding) pull = 0f }
        val drag = rememberDraggableState { delta -> pull = (pull + delta).coerceAtLeast(0f) }
        Column(
            Modifier.graphicsLayer { translationY = pull }.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 12.dp)
                .verticalScroll(scroll).padding(bottom = 9.dp)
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
                                lerp(Color.White, palette.glassTint, .46f), Color.White,
                                lerp(Color.White, palette.glassTint, .62f)
                            )),
                            shape
                        )
                        .border(2.dp, Brush.linearGradient(listOf(Color.White, Color(0xFFEDD3FF), Color.White)), shape)
                        .padding(3.dp).border(.75.dp, Color.White.copy(alpha = .82f), RoundedCornerShape(31.dp))
                        .padding(horizontal = 12.dp, vertical = 13.dp)
                ) {
                    Column(Modifier.fillMaxWidth().draggable(
                        state = drag, orientation = Orientation.Vertical,
                        enabled = enabled && adding && !diary.saving && diary.pending == null,
                        onDragStopped = {
                            if (pull >= threshold) onClose() else pull = 0f
                        }
                    )) {
                        Box(Modifier.align(Alignment.CenterHorizontally).width(38.dp).height(4.dp)
                            .background(Plum.copy(.22f), Capsule))
                        Column(Modifier.fillMaxWidth(.71f).padding(start = 8.dp, top = 5.dp, bottom = 10.dp)) {
                            Text(
                                title, Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }, color = Plum,
                                fontFamily = Nunito, fontWeight = FontWeight.Black,
                                fontSize = 21.sp, lineHeight = 25.sp
                            )
                            Text(
                                selected.format(fullDate), color = Plum, fontFamily = Nunito,
                                fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp
                            )
                        }
                    }
                    key(selected) {
                        when {
                            configuring -> QuickSettingsEditor(store, enabled && adding, diary) {
                                diary.configureQuick(false)
                            }
                            period != null -> Column(
                                Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                PeriodFields(
                                    period.original, period.period, periods, today, saving = !enabled || !adding,
                                    chooseEnd = false, onClose = onClose, onSave = onPeriodChange, inlinePanel = true
                                ) { period.period = it }
                            }
                            else -> QuickFields(store, diary, selected, today, enabled && adding, draft,
                                onConfigure = { diary.configureQuick(true) },
                                onMark = { diary.beginQuickPeriod(selected, periods) }, onClose = onClose)
                        }
                    }
                }
                if (showPeek) WettyLayer(layers.getOrNull(1), R.drawable.wetty_peek_in_static_front, peek)
            }
        }
    }
}
