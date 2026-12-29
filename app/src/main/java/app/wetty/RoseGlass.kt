package app.wetty

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize

// This is also the texture sampled by the glass. Coordinates are relative to the app root.
private fun roseBackdrop(width: Float, height: Float, palette: WettyPalette) = LinearGradient(
    0f, 0f, width, height,
    palette.backdrop.map { it.toArgb() }.toIntArray(),
    floatArrayOf(0f, .32f, .63f, 1f),
    Shader.TileMode.CLAMP
)

internal fun Modifier.roseBackdrop(palette: WettyPalette) = drawWithCache {
    val paint = Paint().apply { shader = roseBackdrop(size.width, size.height, palette) }
    onDrawBehind {
        drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) }
    }
}

@RequiresApi(33)
internal class RoseGlass(
    private val width: Float,
    private val height: Float,
    rootSize: IntSize,
    palette: WettyPalette
) {
    private val material = RuntimeShader(ROSE_GLASS).apply {
        setFloatUniform("bounds", width, height)
        setInputShader("backdrop", roseBackdrop(rootSize.width.toFloat(), rootSize.height.toFloat(), palette))
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = material }

    fun draw(canvas: Canvas, origin: Offset, touch: Offset, pressure: Float) {
        val x = if (touch == Offset.Unspecified) width * .23f else touch.x.coerceIn(0f, width)
        val y = if (touch == Offset.Unspecified) height * .32f else touch.y.coerceIn(0f, height)
        material.setFloatUniform("origin", origin.x, origin.y)
        material.setFloatUniform("touch", x, y)
        material.setFloatUniform("pressure", pressure.coerceIn(0f, 1f))
        canvas.drawRoundRect(0f, 0f, width, height, height / 2f, height / 2f, paint)
    }
}

private const val ROSE_GLASS = """
    uniform float2 bounds;
    uniform float2 origin;
    uniform float2 touch;
    uniform float pressure;
    uniform shader backdrop;

    half4 main(float2 p) {
        float h = bounds.y;
        float radius = h * 0.5;
        float2 center = float2(clamp(p.x, radius, bounds.x - radius), radius);
        float2 radial = (p - center) / radius;
        float distanceFromCenter = length(radial);
        float2 normal = radial / max(distanceFromCenter, 0.001);
        float lip = smoothstep(0.61, 1.0, distanceFromCenter);
        float2 delta = (p - touch) / h;
        float contact = exp(-dot(delta, delta) * 2.4) * pressure;
        float2 ray = p - normal * h * (0.25 + 0.21 * contact) * lip;
        ray += (touch - p) * contact * 0.32;
        half3 transmitted = backdrop.eval(origin + ray).rgb;

        // A ruby core preserves contrast. A wider, clearer bevel lets the tint fall away.
        float y = p.y / h;
        float volume = 0.28 + 0.50 * smoothstep(0.0, 0.56, 1.0 - y);
        volume += 0.19 * distanceFromCenter;
        half3 ruby = mix(half3(0.68, 0.012, 0.26), half3(0.89, 0.094, 0.40), volume);
        half3 glass = mix(ruby, transmitted, 0.025 + 0.44 * lip);
        glass = mix(glass, half3(1.0, 0.35, 0.62), lip * 0.22);

        // Reflect a broad softbox on the upper-left bevel and a cooler return on the far edge.
        float topLight = max(dot(normal, float2(-0.54, -0.84)), 0.0);
        float bottomLight = max(dot(normal, float2(0.56, 0.83)), 0.0);
        float leftFalloff = 1.0 - smoothstep(0.05, 0.31, p.x / bounds.x);
        float rightFalloff = smoothstep(0.60, 0.99, p.x / bounds.x);
        float broad = lip * topLight * (0.14 + 0.64 * leftFalloff);
        float rim = smoothstep(0.93, 0.99, distanceFromCenter);
        float returnLight = bottomLight * rightFalloff * (0.38 * lip + 0.24 * rim);
        glass += half3(0.10, 0.29, 0.25) * broad;
        glass = mix(glass, half3(1.0, 0.83, 0.96), returnLight);
        glass = mix(glass, half3(1.0, 0.92, 0.99), rim * topLight * (0.12 + 0.65 * leftFalloff));

        // The finger bends the inner caustic and pulls a specular reflection along the rim.
        float causticCenter = 0.80 - 0.16 * contact;
        float band = abs(distanceFromCenter - causticCenter);
        float caustic = 1.0 - smoothstep(0.025, 0.16, band);
        float side = mix(0.58, 1.0, smoothstep(-0.26, 0.26, delta.y));
        float gloss = (1.0 - smoothstep(0.012, 0.054, abs(distanceFromCenter - 0.92)));
        float facet = contact * gloss * side;
        float crescent = contact * caustic * 0.42;
        glass = mix(glass, half3(0.92, 0.42, 0.83), crescent);
        glass = mix(glass, half3(1.0, 0.89, 0.98), min(0.90, facet * 0.84 + contact * rim * 0.36));

        // A narrow moving reflection sits above the label, following the rounded ends of the bevel.
        float2 normalLight = normalize(float2(normal.x * 0.62, -1.0));
        float nearTop = max(dot(normal, normalLight), 0.0);
        float arc = 1.0 - smoothstep(0.014, 0.085, abs(distanceFromCenter - 0.85));
        float movingReflection = exp(-delta.x * delta.x * 4.8) * arc * pow(nearTop, 7.0) * pressure;
        glass = mix(glass, half3(1.0, 0.94, 1.0), movingReflection * 0.97);
        return half4(glass, 1.0);
    }
"""
