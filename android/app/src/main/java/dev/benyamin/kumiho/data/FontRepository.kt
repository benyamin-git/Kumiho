package dev.benyamin.kumiho.data

import dev.benyamin.kumiho.ui.theme.AppFont
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owns the App / System font choice. It watches the stored id, resolves absent
 * or unknown values to the house App font, and writes the choice back through
 * [FontPreferences]. The theme pipeline is untouched: this only selects the
 * typography family.
 */
class FontRepository(
    private val prefs: FontPreferences,
    private val scope: CoroutineScope,
) {
    private val stateFlow = MutableStateFlow(AppFont.Default)

    /** The resolved font choice, App until storage settles. */
    val preference: StateFlow<AppFont> = stateFlow.asStateFlow()

    private var observeJob: Job? = null

    /** Starts watching the stored preference. Idempotent. */
    fun start() {
        if (observeJob?.isActive == true) return
        observeJob = scope.launch {
            prefs.font.collect { stateFlow.value = AppFont.fromId(it) }
        }
    }

    /** Persists a choice; the observer publishes it. */
    fun setFont(font: AppFont) {
        scope.launch { prefs.setFont(font.id) }
    }
}
