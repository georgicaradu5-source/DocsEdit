// Bucățile din aplicație de care au nevoie textele (i18n/), dar care depind de Android.
// Dacă în aplicație apare un caz nou de SafeSave.Failure, testele nu mai compilează până nu e adăugat și aici.
package com.editordocs.app

object SafeSave {
    enum class Failure { NOT_TOUCHED, RESTORED, NOT_RESTORED, NEW_FILE_BAD, NO_BACKUP }
}

object Backups {
    const val PER_DOCUMENT = 5
    const val PER_PDF = 3
}
