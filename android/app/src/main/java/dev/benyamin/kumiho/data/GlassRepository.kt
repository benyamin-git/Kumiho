package dev.benyamin.kumiho.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owns the Glass effects choice. The state is null until DataStore has been
 * read once, so the app root can hold the first frame instead of flashing
 * glass for a user who stored `off`. Absent storage means on.
 */
class GlassRepository(
    private val prefs: GlassPreferences,
    private val scope: CoroutineScope,
) {
    private val stateFlow = MutableStateFlow<Boolean?>(null)

    /** Null until the stored choice has been read; then the resolved value. */
    val enabled: StateFlow<Boolean?> = stateFlow.asStateFlow()

    private var observeJob: Job? = null

    /** Starts watching the stored preference. Idempotent. */
    fun start() {
        if (observeJob?.isActive == true) return
        observeJob = scope.launch {
            prefs.glass.collect { stateFlow.value = it }
        }
    }

    /** Persists the choice; the observer publishes it. */
    fun setEnabled(enabled: Boolean) {
        scope.launch { prefs.setGlass(enabled) }
    }
}
