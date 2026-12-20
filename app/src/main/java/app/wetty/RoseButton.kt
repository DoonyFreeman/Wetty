package app.wetty

import android.graphics.Paint
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.withScale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

private const val PressMillis = 80
private val SurfaceTravel = 2.dp

@Composable
fun RoseButton(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailingIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    RoseControl(modifier.heightIn(min = 60.dp), enabled, onClick) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f, fill = false)) {
                Label(label, 21, true, if (enabled) Color.White else Plum)
            }
            if (trailingIcon != null) {
                Spacer(Modifier.width(9.dp))
                trailingIcon()
            }
        }
    }
}

@Composable
internal fun RoseControl(
    modifier: Modifier,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressure = remember { Animatable(0f) }
    val focused = interaction.collectIsFocusedAsState()
    val touch = remember { mutableStateOf(Offset.Unspecified) }
    val origin = remember { mutableStateOf(Offset.Zero) }
    val rootSize = remember { mutableStateOf(IntSize.Zero) }
    val gestureLight = if (enabled) Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            touch.value = down.position
            do {
                val pointer = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                if (pointer?.pressed == true) touch.value = pointer.position
            } while (pointer?.pressed == true)
        }
    } else Modifier

    LaunchedEffect(interaction) {
        val durationScale = currentCoroutineContext()[MotionDurationScale]
        interaction.interactions.filterIsInstance<PressInteraction>().collectLatest { event ->
            val animationsOff = durationScale?.scaleFactor == 0f
            val target = if (event is PressInteraction.Press) 1f else 0f
            if (animationsOff) {
                pressure.snapTo(target)
            } else if (event is PressInteraction.Press) {
                pressure.animateTo(1f, tween(PressMillis))
            } else {
                // Scroll containers can report down and up together on a quick tap.
                if (event is PressInteraction.Release && pressure.value < .72f) {
                    pressure.animateTo(.72f, tween(48))
                }
                pressure.animateTo(0f, spring(
                    dampingRatio = .66f, stiffness = Spring.StiffnessMedium, visibilityThreshold = .025f
                ))
            }
        }
    }

    Box(
        modifier
            .onGloballyPositioned {
                origin.value = it.positionInRoot()
                rootSize.value = it.findRootCoordinates().size
            }
            .then(gestureLight)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button,
                enabled = enabled, onClick = onClick)
            .roseSurface(enabled, LocalWettyPalette.current, { pressure.value }, { focused.value }, { touch.value },
                { origin.value }, { rootSize.value })
            .widthIn(min = 48.dp).heightIn(min = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.graphicsLayer { translationY = SurfaceTravel.toPx() * pressure.value }) {
            content()
        }
    }
}

private fun Modifier.roseSurface(
    enabled: Boolean,
    palette: WettyPalette,
    pressure: () -> Float,
    focused: () -> Boolean,
    touch: () -> Offset,
    origin: () -> Offset,
    rootSize: () -> IntSize
) = drawWithCache {
    val w = size.width
    val h = size.height
    val backdropSize = rootSize()
    val glass = if (enabled && w >= h && h > 0f && backdropSize != IntSize.Zero &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        RoseGlass(w, h, backdropSize, palette)
    } else null
    val radius = h / 2f
    val corners = CornerRadius(radius)
    val mask = Path().apply {
        addRoundRect(RoundRect(Rect(Offset.Zero, size), radius, radius))
    }
    val body = if (enabled) Brush.verticalGradient(
        0f to Color(0xFFFFB5CF), .12f to Color(0xFFFF7CB1), .39f to Color(0xFFDC3478),
        .71f to Color(0xFFC01658), .88f to Color(0xFFDB296B), 1f to Color(0xFFFF75A1),
        endY = h
    ) else Brush.verticalGradient(
        listOf(Color(0xFFFFD6E4), Color(0xFFEAB2C8), Color(0xFFF9CCD9)), endY = h
    )
    val leftGlow = Brush.radialGradient(
        listOf(Color(0xD9FFB9DF), Color(0x42FF81BA), Color.Transparent),
        center = Offset(h * .39f, h * .04f), radius = h * 1.33f
    )
    val rightGlow = Brush.radialGradient(
        listOf(Color(0xFFFFBDCF), Color(0x67FF699C), Color.Transparent),
        center = Offset(w - h * .29f, h * 1.06f), radius = h * 1.08f
    )
    val upperArc = Path().apply {
        moveTo(h * .14f, h * .40f)
        cubicTo(h * .26f, h * .11f, h * .49f, h * .065f, h * .79f, h * .105f)
        cubicTo(h * .99f, h * .14f, h * 1.13f, h * .13f, h * 1.46f, h * .12f)
    }
    val reflection = Path().apply {
        moveTo(h * .12f, h * .45f)
        cubicTo(h * .17f, h * .22f, h * .36f, h * .066f, h * .66f, h * .082f)
        cubicTo(h * .84f, h * .09f, h * .99f, h * .13f, h * 1.17f, h * .126f)
        cubicTo(h * .84f, h * .17f, h * .51f, h * .14f, h * .34f, h * .28f)
        cubicTo(h * .23f, h * .36f, h * .20f, h * .48f, h * .12f, h * .45f)
        close()
    }
    val upperLight = Brush.linearGradient(
        0f to Color(0xB3FFF4FA), .24f to Color.White, .58f to Color(0xB3FFF4FA),
        1f to Color.Transparent, end = Offset(h * 1.44f, 0f)
    )
    val lowerArc = Path().apply {
        moveTo(w - h * 1.20f, h * .90f)
        cubicTo(w - h * .74f, h * .91f, w - h * .32f, h * .98f, w - h * .13f, h * .61f)
    }
    val lowerLight = Brush.linearGradient(
        0f to Color.Transparent, .63f to Color(0xFFFFCEE1), 1f to Color(0xFFFFE6EC),
        start = Offset(w - h * 1.2f, h), end = Offset(w, h * .61f)
    )
    val edge = Brush.verticalGradient(
        0f to Color(0xCBFFFFFF), .32f to Color(0x44FFFFFF), .68f to Color(0x11FFFFFF),
        1f to Color(0xAEFFDAE4), endY = h
    )
    val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.Transparent.toArgb()
        setShadowLayer(h * .16f, 0f, h * .10f, Color(0x75D62469).toArgb())
    }
    val contactShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.Transparent.toArgb()
        setShadowLayer(h * .058f, 0f, h * .040f, Color(0x5FA91152).toArgb())
    }
    val haloStroke = Stroke(h * .095f, cap = StrokeCap.Round)
    val shineStroke = Stroke(h * .035f, cap = StrokeCap.Round)
    val edgeStroke = Stroke(1.4.dp.toPx())
    val travel = SurfaceTravel.toPx()
    val focusStroke = Stroke(2.dp.toPx())

    onDrawBehind {
        val press = pressure().coerceIn(-.12f, 1f)
        if (enabled) drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val spread = 1f - .5f * press
            native.withScale(1f, spread, w * .5f, h * .95f) {
                drawRoundRect(h * .04f, h * .17f, w - h * .04f, h * .98f, radius, radius, shadow)
                drawRoundRect(h * .12f, h * .48f, w - h * .12f, h * .97f, radius, radius, contactShadow)
            }
        }
        withTransform({
            translate(top = travel * press)
            scale(1f + .01f * press, 1f - .06f * press, center)
        }) {
            val canvas = drawContext.canvas.nativeCanvas
            val drawGlass = glass.takeIf { canvas.isHardwareAccelerated }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawGlass != null) {
                drawGlass.draw(canvas, origin(), touch(), press)
            } else {
                drawRoundRect(body, cornerRadius = corners)
            }
            clipPath(mask) {
                if (enabled && drawGlass == null) {
                    drawRoundRect(leftGlow, cornerRadius = corners)
                    drawRoundRect(rightGlow, cornerRadius = corners, alpha = .73f + press * .24f)
                }
                drawRoundRect(edge, cornerRadius = corners, style = edgeStroke)
                if (enabled) {
                    withTransform({ translate(top = h * .058f * press) }) {
                        drawPath(upperArc, upperLight, alpha = .33f, style = haloStroke)
                        drawPath(reflection, upperLight, alpha = 1f - .43f * press)
                    }
                    drawPath(lowerArc, lowerLight, alpha = .56f + press * .31f, style = shineStroke)
                }
            }
        }
        if (enabled && focused()) {
            drawRoundRect(Plum, cornerRadius = corners, style = focusStroke)
        }
    }
}
