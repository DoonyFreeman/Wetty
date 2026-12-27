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

@Composable
fun Modifier.glass() = clip(RoundedCornerShape(30.dp))
    .background(Brush.verticalGradient(listOf(Color.White.copy(.8f), LocalWettyPalette.current.glassTint, Color.White.copy(.5f))))
    .border(1.5.dp, Color.White, RoundedCornerShape(30.dp))

@Composable
internal fun Modifier.roseFramedGlass(opaque: Boolean = false): Modifier {
    val shape = RoundedCornerShape(30.dp)
    return shadow(7.dp, shape, spotColor = Berry.copy(alpha = .26f))
        .then(if (opaque) Modifier.background(Color.White, shape) else Modifier)
        .glass().border(
            3.dp, Brush.linearGradient(listOf(Color.White, Color(0xFFFDD8ED), Color(0xFFF2DDFC), Color.White)),
            shape
        )
}
