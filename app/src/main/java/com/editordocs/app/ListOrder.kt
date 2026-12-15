package com.editordocs.app

import android.content.Context
import com.editordocs.app.i18n.I18n
import java.text.Collator

/** Ordinea listei Recente. */
enum class RecentSort { RECENT, NAME_AZ, NAME_ZA, TYPE, LOCATION }

/** Ce tipuri de fișiere arată lista Recente. */
enum class RecentFilter { ALL, WORD, PDF }

/** Ordinea copiilor de siguranță. */
enum class BackupSort { DOCUMENT, NEWEST, OLDEST, LARGEST }

/** Alegerile de sortare și filtrare, ținute minte în setările aplicației. */
object ListOrder {
    private const val PREFS = "setari"
    private const val RECENT_SORT = "recente_ordine"
    private const val RECENT_FILTER = "recente_filtru"
    private const val BACKUP_SORT = "copii_ordine"

    private inline fun <reified E : Enum<E>> read(context: Context, key: String, default: E): E {
        val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, null)
        return enumValues<E>().firstOrNull { it.name == name } ?: default
    }

    private fun write(context: Context, key: String, value: Enum<*>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(key, value.name).apply()
    }

    fun recentSort(context: Context) = read(context, RECENT_SORT, RecentSort.RECENT)
    fun setRecentSort(context: Context, v: RecentSort) = write(context, RECENT_SORT, v)
    fun recentFilter(context: Context) = read(context, RECENT_FILTER, RecentFilter.ALL)
    fun setRecentFilter(context: Context, v: RecentFilter) = write(context, RECENT_FILTER, v)
    fun backupSort(context: Context) = read(context, BACKUP_SORT, BackupSort.DOCUMENT)
    fun setBackupSort(context: Context, v: BackupSort) = write(context, BACKUP_SORT, v)

    /** Compară nume ca un om: fără să țină cont de litere mari și cu diacriticele la locul lor (ș după s). */
    private fun collator(): Collator = Collator.getInstance(I18n.locale).apply { strength = Collator.SECONDARY }

    /** Lista Recente filtrată și ordonată. [locationOf] dă locația afișată (deja tradusă). */
    fun arrange(
        list: List<RecentFile>,
        sort: RecentSort,
        filter: RecentFilter,
        locationOf: (RecentFile) -> String,
    ): List<RecentFile> {
        val shown = when (filter) {
            RecentFilter.ALL -> list
            RecentFilter.WORD -> list.filter { it.kind == FileKind.DOCX }
            RecentFilter.PDF -> list.filter { it.kind == FileKind.PDF }
        }
        val c = collator()
        val byName = Comparator<RecentFile> { a, b -> c.compare(a.name, b.name) }
        val newest = compareByDescending<RecentFile> { it.time }
        return when (sort) {
            RecentSort.RECENT -> shown.sortedWith(newest)
            RecentSort.NAME_AZ -> shown.sortedWith(byName.then(newest))
            RecentSort.NAME_ZA -> shown.sortedWith(byName.reversed().then(newest))
            RecentSort.TYPE -> shown.sortedWith(compareBy<RecentFile> { if (it.kind == FileKind.PDF) 1 else 0 }.then(newest))
            // Fișierele fără locație cunoscută la sfârșit.
            RecentSort.LOCATION -> shown.sortedWith(
                compareBy<RecentFile> { locationOf(it).isEmpty() }
                    .then { a, b -> c.compare(locationOf(a), locationOf(b)) }
                    .then(byName)
            )
        }
    }
}
