package com.orbitara.astrology.ui.components

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.LibraryProgress

/** Each reading surface sees saves and completions made by any other open surface. */
@Composable
internal fun rememberLibraryProgress(): Pair<LibraryProgress, LibraryProgress.Snapshot> {
    val context = LocalContext.current
    val epoch = AccountScopedData.epoch.intValue
    val identity = LibraryProgress.identity(context)
    val store = remember(context, identity, epoch) { LibraryProgress(context, identity) }
    val edition by com.orbitara.astrology.data.PublishedLibrary.revision.collectAsState()
    var state by remember(store) { mutableStateOf(store.snapshot()) }
    DisposableEffect(store, edition) {
        val stop = store.observe { state = store.snapshot() }
        state = store.snapshot()
        onDispose(stop)
    }
    return store to state
}
