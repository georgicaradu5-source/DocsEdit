package com.editordocs.app

import android.system.ErrnoException
import android.system.OsConstants

object Storage {
    /** Eroarea [e] înseamnă că s-a terminat locul de pe telefon? */
    fun isFull(e: Throwable): Boolean =
        generateSequence(e) { it.cause }.take(5).any { it is ErrnoException && it.errno == OsConstants.ENOSPC }
}
