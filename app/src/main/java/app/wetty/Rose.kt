package app.wetty

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

val Rose = Color(0xFFFEEBEC)
val Plum = Color(0xFF59103A)
val Berry = Color(0xFFC52365)
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val Nunito = FontFamily(
    Font(R.font.nunito, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(550))),
    Font(R.font.nunito, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(730))),
    Font(R.font.nunito, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(950)))
)
val Capsule = RoundedCornerShape(50)

@Composable
fun Label(value: String, size: Int = 17, bold: Boolean = false, color: Color = Plum) {
    Text(value, fontFamily = Nunito, fontWeight = when {
        size >= 26 -> FontWeight.Black
        bold -> FontWeight.Bold
        else -> FontWeight.Normal
    }, fontSize = size.sp, lineHeight = (size * 1.24f).sp, color = color, textAlign = TextAlign.Center)
}

@Composable
fun RoseButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .965f else 1f, label = "button")
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 26.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(10.dp, Capsule, ambientColor = Berry, spotColor = Berry)
            .clip(Capsule)
            .background(Brush.verticalGradient(listOf(
                Color(0xFFFF98C2), Color(0xFFCF2268), Color(0xFFB91458), Color(0xFFFF70AC)
            )))
            .border(1.5.dp, Color.White.copy(alpha = .92f), Capsule)
            .drawWithContent {
                val inset = 4.dp.toPx()
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = .75f), Color.Transparent, Color.White.copy(alpha = .45f))),
                    Offset(inset, inset), Size(size.width - 2*inset, size.height - 2*inset),
                    androidx.compose.ui.geometry.CornerRadius(size.height/2), style = Stroke(1.dp.toPx())
                )
                drawOval(Color.White.copy(alpha = .6f), Offset(19.dp.toPx(), 5.dp.toPx()), Size(25.dp.toPx(), 3.dp.toPx()))
                drawContent()
            }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, enabled = enabled, onClick = onClick)
            .heightIn(min = 62.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Label(label, 21, true, Color.White)
    }
}

fun Modifier.glass() = clip(RoundedCornerShape(30.dp))
    .background(Brush.verticalGradient(listOf(Color.White.copy(.8f), Color(0xFFFFDCE9), Color.White.copy(.5f))))
    .border(1.5.dp, Color.White, RoundedCornerShape(30.dp))
