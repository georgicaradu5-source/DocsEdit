package com.editordocs.app.ui.editor

import com.editordocs.app.core.ParagraphBlock
import com.editordocs.app.core.TextMatch

/** Potrivirile căutării și care dintre ele e cea curentă (pentru evidențiere în document). */
class SearchHits(val matches: List<TextMatch>, val current: Int) {
    /** Pentru fiecare paragraf: (indexul potrivirii, potrivirea). */
    val byPara: Map<ParagraphBlock, List<IndexedValue<TextMatch>>> = matches.withIndex().groupBy { it.value.p }
    val currentMatch: TextMatch? get() = matches.getOrNull(current)
}
