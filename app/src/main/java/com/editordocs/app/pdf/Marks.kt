package com.editordocs.app.pdf

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color

/**
 * Ce adaugi peste o pagină PDF.
 * Pozițiile sunt păstrate ca fracții din pagină (0..1), ca să nu depindă
 * de mărimea ecranului. Grosimea și mărimea textului sunt fracții din lățimea paginii.
 */
sealed interface Mark {
    val color: Color

    data class Stroke(
        val points: List<Offset>,
        override val color: Color,
        val width: Float,
        val highlighter: Boolean,
    ) : Mark

    data class Note(
        val position: Offset,
        val text: String,
        override val color: Color,
        val size: Float,
    ) : Mark
}

/** O pagină din PDF și ce am adăugat pe ea. */
class PageEdits(
    /** Numărul paginii în fișierul original (de la 0). */
    val index: Int,
    /** lățime / înălțime */
    val aspect: Float,
) {
    val marks: SnapshotStateList<Mark> = mutableStateListOf()
}

/** Înălțimea unui rând de text, ca fracție din înălțimea paginii. */
fun lineStep(note: Mark.Note, aspect: Float): Float = note.size * aspect * 1.25f
