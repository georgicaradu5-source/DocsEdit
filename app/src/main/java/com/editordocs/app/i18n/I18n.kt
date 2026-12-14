package com.editordocs.app.i18n

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import java.util.Locale

/** Limbile aplicației. Numele și explicația sunt scrise în limba respectivă, ca să le recunoască oricine. */
enum class Lang(val code: String, val nativeName: String, val tip: String) {
    RO("ro", "Română", "Aplicația va fi în limba română."),
    EN("en", "English", "The app will be in English."),
}

/**
 * Limba aleasă și textele ei.
 *
 * Toate textele aplicației stau în [Strings], cu câte o variantă pentru fiecare limbă ([RoStrings], [EnStrings]).
 * Dacă adaugi un text nou în [Strings], compilarea cere traducerea lui în toate limbile, așa că nu rămâne nimic netradus.
 *
 * Limba e ținută într-o stare Compose: orice ecran care citește [S] se redesenează singur când schimbi limba,
 * fără să repornească aplicația (și fără să pierzi documentul deschis).
 */
object I18n {
    private const val PREFS = "setari"
    private const val KEY = "limba"

    private val state = mutableStateOf(Lang.RO)

    val lang: Lang get() = state.value

    val strings: Strings get() = when (state.value) {
        Lang.RO -> RoStrings
        Lang.EN -> EnStrings
    }

    /** Pentru date și numere (de exemplu 4.343 în română, 4,343 în engleză). */
    val locale: Locale get() = Locale.forLanguageTag(state.value.code)

    /** Citește limba salvată; prima dată o alege după limba telefonului (română dacă telefonul e în română, altfel engleză). */
    fun init(context: Context) {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        state.value = Lang.entries.firstOrNull { it.code == saved }
            ?: if (Locale.getDefault().language == "ro") Lang.RO else Lang.EN
    }

    fun set(context: Context, lang: Lang) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, lang.code).apply()
        state.value = lang
    }
}

/** Textele aplicației în limba aleasă (de exemplu `S.common.save`). */
val S: Strings get() = I18n.strings
