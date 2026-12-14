package com.editordocs.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Durata totală a animației de pornire, în milisecunde. */
private const val TOTAL = 2300f

/**
 * Ecranul de pornire. Povestea lui e accentul: cel galben din logo e același cu cele din „Documénté”.
 * 1. degradeul albastru-violet umple ecranul pornind din centru;
 * 2. „D”-ul alb se desenează, cu o strălucire în jur;
 * 3. accentul galben vine în zbor ca o stea căzătoare și „aterizează” cu un val de lumină și scântei;
 * 4. numele apare literă cu literă, iar cele două „é” se aprind galben;
 * 5. totul se strânge într-un cerc spre centru și dezvăluie aplicația.
 */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val time = remember { Animatable(0f) }
    val view = LocalView.current
    LaunchedEffect(Unit) {
        // Pornim doar când fereastra se vede cu adevărat (ex. după „Deschide” din instalator),
        // altfel animația s-ar termina înainte să apuci s-o vezi.
        val start = System.currentTimeMillis()
        while (!view.hasWindowFocus() && System.currentTimeMillis() - start < 3000) delay(16)
        time.animateTo(TOTAL, tween(TOTAL.toInt(), easing = LinearEasing))
        onDone()
    }
    val t = time.value
    val background = MaterialTheme.colorScheme.background
    val density = LocalDensity.current
    val logoSize = 132.dp
    val lift = (-44).dp

    Box(
        Modifier
            .fillMaxSize()
            .drawWithContent {
                // 5. Ieșirea: un cerc care se strânge spre centru (în jurul lui se vede deja aplicația).
                val exit = ease(seg(t, 1880f, TOTAL))
                val maxR = hypot(size.width, size.height) / 2f
                if (exit <= 0f) {
                    drawContent()
                } else {
                    val r = maxR * (1f - exit)
                    val circle = Path().apply { addOval(Rect(center, r)) }
                    clipPath(circle) { this@drawWithContent.drawContent() }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Fundalul și „inundarea” cu degradeu.
        Canvas(Modifier.fillMaxSize()) {
            drawRect(background)
            val maxR = hypot(size.width, size.height) / 2f
            val r = maxR * easeOut(seg(t, 0f, 520f))
            if (r > 0f) {
                drawCircle(
                    Brush.linearGradient(listOf(BrandBlue, BrandViolet), Offset.Zero, Offset(size.width, size.height)),
                    radius = r,
                    center = center,
                )
            }
        }

        val exit = ease(seg(t, 1880f, TOTAL))
        // Logo-ul (D + accent) și efectele lui.
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1f + 0.18f * exit
                    scaleX = s
                    scaleY = s
                    alpha = 1f - exit
                },
        ) {
            val l = with(density) { logoSize.toPx() }
            val k = l / 108f
            val ox = center.x - l / 2f
            val oy = center.y - l / 2f + with(density) { lift.toPx() }
            fun pt(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)

            // 2. „D”-ul, desenat treptat, cu strălucire.
            val draw = easeInOut(seg(t, 300f, 980f))
            if (draw > 0f) {
                val d = Path().apply {
                    moveTo(pt(36f, 34f).x, pt(36f, 34f).y)
                    lineTo(pt(54f, 34f).x, pt(54f, 34f).y)
                    arcTo(Rect(pt(32f, 34f), pt(76f, 78f)), -90f, 180f, false)
                    lineTo(pt(36f, 78f).x, pt(36f, 78f).y)
                    close()
                }
                val part = if (draw >= 1f) d else Path().also {
                    val m = PathMeasure()
                    m.setPath(d, false)
                    m.getSegment(0f, m.length * draw, it, true)
                }
                drawPath(part, Color.White.copy(alpha = 0.16f), style = Stroke(26f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(part, Color.White.copy(alpha = 0.22f), style = Stroke(16f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(part, Color.White, style = Stroke(9f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            // 3. Accentul: stea căzătoare care vine din dreapta-sus, pe direcția lui.
            val a0 = pt(50f, 18f)
            val a1 = pt(64f, 10f)
            val dir = (a1 - a0).let { v -> v / sqrt(v.x * v.x + v.y * v.y) }
            val fly = seg(t, 860f, 1180f)
            if (fly > 0f) {
                val travel = size.width * 0.9f
                val p = easeOut(fly)
                val shift = dir * (travel * (1f - p))
                val head = a1 + shift
                val tail = a0 + shift
                // Dâra din urmă (mai lungă cât timp zboară).
                if (fly < 1f) {
                    val trail = tail + dir * (travel * 0.55f * (1f - p))
                    drawLine(
                        Brush.linearGradient(listOf(BrandYellow.copy(alpha = 0f), BrandYellow.copy(alpha = 0.7f)), trail, head),
                        start = trail, end = head, strokeWidth = 4f * k, cap = StrokeCap.Round,
                    )
                }
                drawLine(BrandYellow, tail, head, strokeWidth = 7f * k, cap = StrokeCap.Round)
            }

            // La aterizare: un val de lumină și scântei.
            val mid = (a0 + a1) / 2f
            val ring = seg(t, 1180f, 1650f)
            if (ring > 0f && ring < 1f) {
                drawCircle(
                    BrandYellow.copy(alpha = 0.9f * (1f - ring)),
                    radius = (8f + 70f * easeOut(ring)) * k,
                    center = mid,
                    style = Stroke(3f * k * (1f - ring) + 0.5f),
                )
            }
            val spark = seg(t, 1180f, 1560f)
            if (spark > 0f && spark < 1f) {
                val e = easeOut(spark)
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0 + 22.5).toFloat()
                    val v = Offset(cos(ang), sin(ang))
                    val r1 = (10f + 26f * e) * k
                    val r2 = r1 + 10f * k * (1f - spark)
                    drawLine(
                        (if (i % 2 == 0) BrandYellow else Color.White).copy(alpha = 1f - spark),
                        mid + v * r1, mid + v * r2, strokeWidth = 2.5f * k, cap = StrokeCap.Round,
                    )
                }
            }
        }

        // 4. Numele, literă cu literă; cele două „é” se aprind galben.
        Row(
            Modifier
                .offset(y = lift + logoSize / 2 + 44.dp)
                .graphicsLayer {
                    val s = 1f + 0.18f * exit
                    scaleX = s
                    scaleY = s
                    alpha = 1f - exit
                },
        ) {
            "Documénté".forEachIndexed { i, ch ->
                val start = 1080f + i * 55f
                val a = easeOut(seg(t, start, start + 240f))
                val glow = if (ch == 'é') 1f - seg(t, start + 240f, start + 700f) else 0f
                Text(
                    ch.toString(),
                    color = lerp(Color.White, BrandYellow, glow),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.graphicsLayer {
                        alpha = a
                        translationY = (1f - a) * 18.dp.toPx()
                        val s = if (ch == 'é') 1f + 0.25f * glow * a else 1f
                        scaleX = s
                        scaleY = s
                    },
                )
            }
        }
    }
}

/** Cât a progresat (0..1) o etapă care ține de la [from] la [to] ms. */
private fun seg(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)
private fun ease(x: Float) = FastOutSlowInEasing.transform(x)
private fun easeOut(x: Float) = 1f - (1f - x) * (1f - x) * (1f - x)
private fun easeInOut(x: Float) = if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f
