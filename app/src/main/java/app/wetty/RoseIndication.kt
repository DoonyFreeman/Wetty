package app.wetty

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// Shared by custom tabs, tiles and rows. RoseControl draws its own glass response.
internal data object RoseIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DrawModifierNode = TouchNode(interactionSource)

    private class TouchNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private val tint = Animatable(0f)
        private var focused by androidx.compose.runtime.mutableStateOf(false)

        override fun onAttach() {
            coroutineScope.launch {
                focused = false
                tint.snapTo(0f)
                val active = mutableSetOf<Interaction>()
                source.interactions.collectLatest { event ->
                    when (event) {
                        is PressInteraction.Press, is FocusInteraction.Focus, is HoverInteraction.Enter -> active.add(event)
                        is PressInteraction.Release -> active.remove(event.press)
                        is PressInteraction.Cancel -> active.remove(event.press)
                        is FocusInteraction.Unfocus -> active.remove(event.focus)
                        is HoverInteraction.Exit -> active.remove(event.enter)
                    }
                    focused = active.any { it is FocusInteraction.Focus }
                    when {
                        active.any { it is PressInteraction.Press } -> tint.snapTo(.14f)
                        active.isNotEmpty() -> tint.animateTo(.08f, tween(90))
                        else -> tint.animateTo(0f, tween(145))
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            val radius = CornerRadius(minOf(size.minDimension / 2, 30.dp.toPx()))
            if (tint.value > 0f) drawRoundRect(Berry, cornerRadius = radius, alpha = tint.value)
            if (focused) drawRoundRect(Berry, cornerRadius = radius, style = Stroke(3.dp.toPx()))
        }
    }
}
