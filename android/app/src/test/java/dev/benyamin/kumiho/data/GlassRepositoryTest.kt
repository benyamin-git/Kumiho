package dev.benyamin.kumiho.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The glass preference pipeline: unresolved until storage answers, then the
 * stored value, so the app root can hold the first frame.
 */
class GlassRepositoryTest {

    private class FakePreferences : GlassPreferences {
        val writes = MutableSharedFlow<Boolean>(replay = 1)
        override val glass = writes
        private var stored = true

        override suspend fun setGlass(enabled: Boolean) {
            stored = enabled
            writes.emit(enabled)
        }

        suspend fun emit(enabled: Boolean) = writes.emit(enabled)

        fun stored(): Boolean = stored
    }

    @Test
    fun `the choice is unresolved until storage loads`() = runBlocking {
        val scope = CoroutineScope(Job() + Dispatchers.Default)
        val repository = GlassRepository(prefs = FakePreferences(), scope = scope)
        try {
            assertNull(repository.enabled.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a stored off choice publishes`() = runBlocking {
        val prefs = FakePreferences()
        val scope = CoroutineScope(Job() + Dispatchers.Default)
        val repository = GlassRepository(prefs = prefs, scope = scope)
        try {
            repository.start()
            prefs.emit(false)
            assertEquals(false, repository.enabled.first { it == false })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `setEnabled persists the choice`() = runBlocking {
        val prefs = FakePreferences()
        val scope = CoroutineScope(Job() + Dispatchers.Default)
        val repository = GlassRepository(prefs = prefs, scope = scope)
        try {
            repository.start()
            repository.setEnabled(false)
            assertEquals(false, repository.enabled.first { it == false })
            assertEquals(false, prefs.stored())
        } finally {
            scope.cancel()
        }
    }
}
