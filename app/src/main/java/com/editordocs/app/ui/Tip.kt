package com.editordocs.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Când ții apăsat pe [content], apare o căsuță mică cu [text] (nu o fereastră).
 * Căsuța rămâne până atingi în altă parte; dacă textul e lung, se poate derula.
 * Textele vin din [com.editordocs.app.i18n.S] (cele care se termină în `Tip`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Tip(text: String, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip {
                Box(Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState())) {
                    Text(text)
                }
            }
        },
        state = rememberTooltipState(isPersistent = true),
    ) {
        content()
    }
}

/**
 * O opțiune dintr-un meniu derulant care, la apăsare lungă, arată căsuța cu explicația [tip].
 * Apăsarea scurtă alege opțiunea, ca înainte.
 */
@Composable
fun TipMenuItem(
    text: @Composable () -> Unit,
    tip: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    Tip(tip) {
        DropdownMenuItem(text = text, onClick = onClick, enabled = enabled, leadingIcon = leadingIcon, trailingIcon = trailingIcon)
    }
}
