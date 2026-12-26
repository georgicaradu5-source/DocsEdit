package androidx.compose.runtime

import androidx.compose.runtime.snapshots.SnapshotStateList

fun <T> mutableStateListOf(): SnapshotStateList<T> = SnapshotStateList()
