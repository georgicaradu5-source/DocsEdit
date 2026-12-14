package com.editordocs.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Ecranul de pornire: logo-ul apare, „D”-ul se desenează, apoi accentul galben și numele.
 * Durează cam o secundă și jumătate, apoi se estompează peste ecranul principal.
 */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val box = remember { Animatable(0f) }      // pătratul cu degradeu: apare și crește
    val stroke = remember { Animatable(0f) }   // „D”-ul se desenează
    val accent = remember { Animatable(0f) }   // accentul galben
    val title = remember { Animatable(0f) }    // numele aplicației
    val fade = remember { Animatable(1f) }     // estomparea finală

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { box.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)) }
            launch { delay(180); stroke.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
            launch { delay(640); accent.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) }
            launch { delay(720); title.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        }
        delay(350)
        fade.animateTo(0f, tween(300))
        onDone()
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedLogo(
                box = box.value, stroke = stroke.value, accent = accent.value,
                modifier = Modifier.size(112.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                "Documénté",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                // Culoarea textului trebuie dată explicit: aici nu suntem într-un Scaffold/Surface.
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.graphicsLayer {
                    alpha = title.value
                    translationY = (1f - title.value) * 24.dp.toPx()
                },
            )
        }
    }
}

/** Logo-ul desenat direct (aceleași forme ca iconița), ca să-l putem anima pe bucăți. */
@Composable
fun AnimatedLogo(box: Float, stroke: Float, accent: Float, modifier: Modifier = Modifier) {
    val measure = remember { PathMeasure() }
    Canvas(modifier.graphicsLayer {
        scaleX = 0.6f + 0.4f * box
        scaleY = 0.6f + 0.4f * box
        alpha = box.coerceIn(0f, 1f)
    }) {
        val k = size.minDimension / 108f
        // Pătratul cu colțuri rotunjite și degradeu albastru -> violet.
        drawRoundRect(
            brush = Brush.linearGradient(listOf(BrandBlue, BrandViolet), Offset.Zero, Offset(size.width, size.height)),
            size = Size(108f * k, 108f * k),
            cornerRadius = CornerRadius(24f * k),
        )
        // „D”-ul alb, desenat treptat.
        val d = Path().apply {
            moveTo(36f * k, 34f * k)
            lineTo(54f * k, 34f * k)
            arcTo(Rect(32f * k, 34f * k, 76f * k, 78f * k), -90f, 180f, false)
            lineTo(36f * k, 78f * k)
            close()
        }
        val partial = if (stroke >= 1f) d else Path().also {
            measure.setPath(d, false)
            measure.getSegment(0f, measure.length * stroke, it, true)
        }
        drawPath(partial, androidx.compose.ui.graphics.Color.White, style = Stroke(9f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Accentul galben „sare” pe poziție.
        if (accent > 0f) {
            val start = Offset(50f * k, 18f * k)
            val end = Offset(64f * k, 10f * k)
            val a = accent.coerceAtLeast(0f)
            drawLine(BrandYellow, start, start + (end - start) * a, strokeWidth = 7f * k, cap = StrokeCap.Round)
        }
    }
}
