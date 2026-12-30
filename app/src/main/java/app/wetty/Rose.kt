package app.wetty

import androidx.compose.foundation.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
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

internal fun roseSelection() = Brush.verticalGradient(
    0f to Color(0xFFFFABC9), .12f to Color(0xFFDD427D), .48f to Berry,
    .82f to Color(0xFFB91C59), 1f to Color(0xFFFF85B4)
)

private val cardShape = RoundedCornerShape(30.dp)

internal fun Modifier.lightCard() = clip(cardShape)
    .background(Color.White)
    .border(1.dp, Color(0xFFE7D9E1), cardShape)

@Composable
fun Modifier.glass() = if (LocalWettyPalette.current == WettyPalette.LightRose) lightCard() else clip(cardShape)
    .background(Brush.verticalGradient(
        0f to Color.White.copy(.93f), .09f to Color.White.copy(.57f),
        .67f to LocalWettyPalette.current.glassTint, 1f to Color.White.copy(.68f)
    ))
    .border(1.5.dp, Color.White, cardShape)

@Composable
internal fun Modifier.roseFramedGlass(opaque: Boolean = false): Modifier {
    if (LocalWettyPalette.current == WettyPalette.LightRose) return lightCard()
    val shape = cardShape
    val tint = LocalWettyPalette.current.swatch
    return shadow(8.dp, shape, ambientColor = tint, spotColor = Berry.copy(alpha = .34f))
        .then(if (opaque) Modifier.background(Color.White, shape) else Modifier)
        .glass().border(
            2.dp, Brush.linearGradient(listOf(
                Color.White, lerp(Color.White, tint, .52f), Color.White,
                lerp(Color.White, tint, .35f), Color.White
            )),
            shape
        )
}
