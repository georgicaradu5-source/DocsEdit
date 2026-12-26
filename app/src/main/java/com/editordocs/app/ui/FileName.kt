package com.editordocs.app.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.editordocs.app.core.FileNames

/**
 * Numele unui fișier într-o listă: cel mult două rânduri. Dacă tot nu încape, se taie la mijloc, ca să se vadă și
 * finalul („varianta 3.docx”). Cititorul de ecran spune numele întreg.
 */
@Composable
fun FileName(name: String, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodyLarge
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val shown = remember(name, width, style, density) {
            FileNames.fit(name) {
                !measurer.measure(it, style, maxLines = 2, constraints = Constraints(maxWidth = width)).hasVisualOverflow
            }
        }
        Text(
            shown,
            style = style,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { contentDescription = name },
        )
    }
}
