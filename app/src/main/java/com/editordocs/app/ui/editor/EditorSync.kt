package com.editordocs.app.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.RecomposeScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.currentRecomposeScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.AnnotatedString
import com.mohamedrejeb.richeditor.model.RichTextState

/**
 * Ține câmpul de scris la zi cu literele venite de la ultima lui desenare.
 *
 * De ce există: biblioteca de scris îi dă câmpului textul din clipa desenării, dar textul cu stiluri îl citește „pe viu”.
 * De obicei nu se vede, fiindcă după o literă câmpul se desenează din nou întreg. Dar când lista se așază chiar atunci
 * (s-a refăcut după o pauză, urmărește cursorul, o tragi cu degetul), se redesena doar partea din interior: text vechi,
 * stiluri noi, cu o literă în plus sau în minus, și aplicația se închidea.
 *
 * Orice așezare a listei trece prin [syncBeforeLayout]; dacă între timp a venit o literă, se redesenează întâi câmpul întreg.
 */
internal class EditorSync {
    private class Field(val state: RichTextState) {
        var drawn: AnnotatedString? = null
        var scope: RecomposeScope? = null
    }

    private val fields = HashSet<Field>()

    /**
     * Se cheamă din funcția care desenează câmpul. Întoarce textul desenat: câmpul trebuie să primească ceva care se schimbă
     * odată cu el, altfel Compose îl sare la redesenare.
     */
    @Composable
    fun track(st: RichTextState): AnnotatedString {
        val text = st.annotatedString
        val here = currentRecomposeScope
        val field = remember(st) { Field(st) }
        SideEffect { field.drawn = text; field.scope = here }
        DisposableEffect(field) {
            fields.add(field)
            onDispose { fields.remove(field) }
        }
        return text
    }

    /** Citirea nu se notează: lista nu trebuie așezată din nou la fiecare literă. */
    fun catchUp() = Snapshot.withoutReadObservation {
        for (f in fields) if (f.state.annotatedString !== f.drawn) f.scope?.invalidate()
    }
}

/** Pe listă, înaintea tuturor: aici ajung și așezările cerute pe loc de derulare. */
internal fun Modifier.syncBeforeLayout(sync: EditorSync): Modifier = layout { measurable, constraints ->
    sync.catchUp()
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** Rămâne pe ecran (și cu tastatura la el), dar nu se vede și nu ocupă loc. */
internal fun Modifier.unseen(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(0, 0) { placeable.placeWithLayer(0, 0) { alpha = 0f } }
}
