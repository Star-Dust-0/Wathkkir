package com.example.utils

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Process-wide background scopes.
 *
 * Receivers used to create a throwaway `CoroutineScope(Dispatchers.IO)` per broadcast: the scope
 * was never cancelled and every call site leaked one. One shared supervisor job also means a
 * failure in one receiver task cannot cancel the others, and the work outlives the broadcast as
 * long as [android.content.BroadcastReceiver.PendingResult] is finished properly.
 */
object AppScopes {
    /** Disk, DataStore and alarm work from receivers and notification actions. */
    val io: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
