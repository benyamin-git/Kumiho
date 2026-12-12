package dev.benyamin.kumiho.data

import dev.benyamin.kumiho.ui.theme.AppFont
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The font preference pipeline: the seam is [FontPreferences], so this runs on
 * the JVM without a DataStore.
 */
class FontRepositoryTest {

    private class FakePreferences(initial: String? = null) : FontPreferences {
        override val font = MutableStateFlow(initial)

        override suspend fun setFont(id: String) {
            font.value = id
        }
    }

    @Test
    fun `the app font is the default until storage loads`() = runBlocking {
        val prefs = FakePreferences()
        val scope = CoroutineScope(Job() + Dispatchers.Default)
        val repository = FontRepository(prefs = prefs, scope = scope)
        try {
            assertEquals(AppFont.APP, repository.preference.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a stored system choice publishes`() = runBlocking {
        val prefs = FakePreferences("system")
        val scope = CoroutineScope(Job() + Dispatchers.Default)
        val repository = FontRepository(prefs = prefs, scope = scope)
        try {
            repository.start()
            assertEquals(AppFont.SYSTEM, repository.preference.first { it == AppFont.SYSTEM })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `an unknown stored id falls back to the app font`() = runBlocking {
        val prefs = FakePreferences("serif")
        val scope = CoroutineScope(Job() + Dispatchers.Default)
        val repository = FontRepository(prefs = prefs, scope = scope)
        try {
            repository.start()
            assertEquals(AppFont.APP, repository.preference.first { it == AppFont.APP })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `setFont persists the choice`() = runBlocking {
        val prefs = FakePreferences()
        val scope = CoroutineScope(Job() + Dispatchers.Default)
        val repository = FontRepository(prefs = prefs, scope = scope)
        try {
            repository.setFont(AppFont.SYSTEM)
            assertEquals("system", prefs.font.first { it == "system" })
        } finally {
            scope.cancel()
        }
    }
}
