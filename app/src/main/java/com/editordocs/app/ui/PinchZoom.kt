package com.editordocs.app.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged

/**
 * Apropiere/depărtare cu două degete. Cu un singur deget totul merge ca înainte
 * (derulare, atingere, desen); doar mișcările cu două degete sunt preluate aici.
 *
 * [onScale] primește cât s-a mărit față de pasul anterior și centrul dintre degete;
 * [onEnd] se apelează când ridici degetele.
 */
fun Modifier.pinchToZoom(onScale: (Float, Offset) -> Unit, onEnd: () -> Unit): Modifier = composed {
    val scale by rememberUpdatedState(onScale)
    val end by rememberUpdatedState(onEnd)
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var pinching = false
            while (true) {
                // Pasul „Initial”: vedem degetele înaintea listei, ca să nu se deruleze în timpul apropierii.
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.none { it.pressed }) break
                if (event.changes.count { it.pressed } >= 2) {
                    val zoom = event.calculateZoom()
                    if (zoom != 1f) {
                        pinching = true
                        scale(zoom, event.calculateCentroid())
                    }
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            }
            if (pinching) end()
        }
    }
}
