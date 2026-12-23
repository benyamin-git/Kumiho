package dev.benyamin.kumiho.ui.logs

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import dev.benyamin.kumiho.engine.LogEntry
import dev.benyamin.kumiho.engine.LogLevel
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoTheme
import dev.benyamin.kumiho.ui.theme.PaletteMapping
import dev.benyamin.kumiho.ui.theme.ThemeId
import java.time.Instant
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The logs console as drawn: the list, the level chips, search, Follow, Clear,
 * Share and per-line copy. Every callback is recorded; no engine or file is
 * touched.
 */
class LogsScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()

    private fun show(state: LogsUiState, launchError: String? = null) {
        val shown = if (state.health.entries == 0 && state.entries.isNotEmpty()) {
            state.copy(
                health = LogsHealth(
                    errors = state.entries.count { it.level == LogLevel.ERROR },
                    warnings = state.entries.count { it.level == LogLevel.WARN },
                    entries = state.entries.size,
                    latest = state.entries.maxOfOrNull { it.time },
                ),
            )
        } else {
            state
        }
        rule.setContent {
            KumihoTheme(
                colors = PaletteMapping.fromJson(
                    dev.benyamin.kumiho.go.mobile.Mobile.palette(
                        ThemeId.LIGHT.id,
                        KumihoAccent.BLUE.id,
                    ),
                    ThemeId.LIGHT,
                    KumihoAccent.BLUE,
                ),
            ) {
                LogsScreen(
                    state = shown,
                    launchError = launchError,
                    actions = LogsActions(
                        onLevelSelected = { calls += "level-${it.name}" },
                        onSearchChange = { calls += "search-$it" },
                        onClearSearch = { calls += "clear-search" },
                        onFollowChange = { calls += "follow-$it" },
                        onClear = { calls += "clear" },
                        onCopyLine = { calls += "copy-${it.message}" },
                        onShare = { calls += "share" },
                        onDismissMessage = { calls += "dismiss" },
                        onRetry = { calls += "retry" },
                    ),
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun theConsoleListsEntriesAndTheCopyButtonForwardsTheLine() {
        show(LogsUiState(loading = false, entries = ENTRIES))

        rule.onNodeWithTag(LogsTags.SCREEN).assertIsDisplayed()
        rule.onNodeWithTag(LogsTags.LIST).assertIsDisplayed()
        rule.onNodeWithText("connected").assertIsDisplayed()
        rule.onNodeWithText("token rejected").assertIsDisplayed()

        rule.onNodeWithTag(LogsTags.copy(1)).performClick()
        rule.waitForIdle()
        assertTrue(calls.contains("copy-token rejected"))
    }

    @Test
    fun theHealthLineShowsTheRetainedCountsAndFollowState() {
        show(LogsUiState(loading = false, entries = ENTRIES))

        rule.onNodeWithTag(LogsTags.HEALTH).assertIsDisplayed()
        rule.onNodeWithTag(LogsTags.HEALTH_ERRORS).assertTextEquals("1 error")
        rule.onNodeWithTag(LogsTags.HEALTH_WARNINGS).assertTextEquals("0 warnings")
        rule.onNodeWithTag(LogsTags.HEALTH_ENTRIES).assertTextEquals("2 entries")
        rule.onNodeWithTag(LogsTags.FOLLOW_STATE, useUnmergedTree = true)
            .assertTextEquals("Following")
        rule.onNodeWithTag(LogsTags.LEVEL).assertTextContains("All")
    }

    @Test
    fun theLevelMenuReportsEverySelection() {
        show(LogsUiState(loading = false, entries = ENTRIES))

        for (level in LogFilterLevel.entries) {
            rule.onNodeWithTag(LogsTags.LEVEL).performClick()
            rule.onNodeWithTag(LogsTags.levelOption(level)).performClick()
        }
        rule.waitForIdle()

        for (level in LogFilterLevel.entries) {
            assertTrue(calls.contains("level-${level.name}"))
        }
    }

    @Test
    fun theOverflowMenuHoldsShareAndClear() {
        show(LogsUiState(loading = false, entries = ENTRIES))

        rule.onNodeWithTag(LogsTags.OVERFLOW).performClick()
        rule.onNodeWithTag(LogsTags.SHARE).performClick()
        rule.onNodeWithTag(LogsTags.OVERFLOW).performClick()
        rule.onNodeWithTag(LogsTags.CLEAR).performClick()
        rule.onNodeWithTag(LogsTags.OVERFLOW).performClick()
        rule.onNodeWithTag(LogsTags.PROBLEMS_ONLY).assertDoesNotExist()
        rule.waitForIdle()

        assertTrue(calls.contains("share"))
        assertTrue(calls.contains("clear"))
    }

    @Test
    fun theOverflowMenuRowsCenterTheirLabels() {
        show(LogsUiState(loading = false, entries = ENTRIES))

        rule.onNodeWithTag(LogsTags.OVERFLOW).performClick()
        rule.waitForIdle()
        val row = rule.onNodeWithTag(LogsTags.SHARE, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val label = rule.onNodeWithText("Share log file", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot

        assertTrue(
            "the overflow label must center vertically in its 48dp row",
            kotlin.math.abs(label.center.y - row.center.y) < 2f,
        )
    }

    @Test
    fun theLevelMenuUsesTheShortLabels() {
        show(LogsUiState(loading = false, entries = ENTRIES))

        rule.onNodeWithTag(LogsTags.LEVEL).assertTextContains("All")
        rule.onNodeWithTag(LogsTags.LEVEL).performClick()
        rule.onNodeWithText("Debug").assertIsDisplayed()
        rule.onNodeWithText("Info").assertIsDisplayed()
        rule.onNodeWithText("Warn").assertIsDisplayed()
        rule.onNodeWithText("Error").assertIsDisplayed()
        rule.onNodeWithText("Warn + Error").assertDoesNotExist()
        rule.onNodeWithText("All levels").assertDoesNotExist()
    }

    @Test
    fun theLevelMenuOffersTheWarnFilter() {
        show(LogsUiState(loading = false, entries = ENTRIES))

        rule.onNodeWithTag(LogsTags.LEVEL).performClick()
        rule.onNodeWithTag(LogsTags.levelOption(LogFilterLevel.WARN)).performClick()
        rule.waitForIdle()

        assertTrue(calls.contains("level-WARN"))
    }

    @Test
    fun typingInSearchReportsTheQueryAndFollowToggles() {
        show(LogsUiState(loading = false, entries = ENTRIES))

        rule.onNodeWithTag(LogsTags.SEARCH_TOGGLE).performClick()
        rule.onNodeWithTag(LogsTags.SEARCH).performTextReplacement("token")
        rule.onNodeWithTag(LogsTags.FOLLOW).performClick()
        rule.waitForIdle()

        assertTrue(calls.contains("search-token"))
        assertTrue(calls.contains("follow-false"))
    }

    @Test
    fun anEmptyConsoleExplainsItselfAndASearchMissNamesTheQuery() {
        show(LogsUiState(loading = false, entries = emptyList()))

        rule.onNodeWithTag(LogsTags.EMPTY).assertIsDisplayed()
        rule.onNodeWithText("No log lines").assertIsDisplayed()
    }

    @Test
    fun aSearchMissShowsTheQueryAndClearIsOffered() {
        show(LogsUiState(loading = false, entries = emptyList(), search = "edg"))

        rule.onNodeWithTag(LogsTags.SEARCH_CLEAR).assertIsDisplayed()
        rule.onNodeWithTag(LogsTags.EMPTY).assertIsDisplayed()
        rule.onNodeWithText("No line matches “edg” at this level.").assertIsDisplayed()

        rule.onNodeWithTag(LogsTags.SEARCH_CLEAR).performClick()
        rule.waitForIdle()
        assertTrue(calls.contains("clear-search"))
    }

    @Test
    fun aClearFailureBannerCanBeDismissed() {
        show(
            LogsUiState(
                loading = false,
                entries = ENTRIES,
                message = LogsMessage.CLEAR_FAILED,
                error = "the file is read-only",
            ),
        )

        rule.onNodeWithTag(LogsTags.MESSAGE_DISMISS).assertIsDisplayed().performClick()
        rule.waitForIdle()
        assertTrue(calls.contains("dismiss"))
    }

    @Test
    fun aShareFailureShowsTheLaunchError() {
        show(
            LogsUiState(loading = false, entries = ENTRIES, message = LogsMessage.EXPORT_FAILED),
            launchError = "No app can share this file.",
        )

        rule.onNodeWithText("No app can share this file.").assertIsDisplayed()
    }

    @Test
    fun searchStaysVisibleAndFocusedWhileFollowingAFullConsole() {
        val fullEntries = (1..40).map { index ->
            LogEntry(
                time = Instant.parse("2026-10-22T12:00:00Z").plusSeconds(index.toLong()),
                level = if (index == 20) LogLevel.ERROR else LogLevel.INFO,
                tag = "net",
                message = if (index == 20) "token rejected" else "connected $index",
            )
        }
        var state by mutableStateOf(
            LogsUiState(
                loading = false,
                entries = fullEntries,
                health = LogsHealth(
                    errors = 1,
                    warnings = 0,
                    entries = fullEntries.size,
                    latest = fullEntries.last().time,
                ),
            ),
        )
        rule.setContent {
            KumihoTheme(
                colors = PaletteMapping.fromJson(
                    dev.benyamin.kumiho.go.mobile.Mobile.palette(
                        ThemeId.LIGHT.id,
                        KumihoAccent.BLUE.id,
                    ),
                    ThemeId.LIGHT,
                    KumihoAccent.BLUE,
                ),
            ) {
                LogsScreen(
                    state = state,
                    actions = LogsActions(
                        onLevelSelected = {},
                        onSearchChange = { query ->
                            state = state.copy(
                                search = query,
                                entries = LogFilter.apply(fullEntries, state.level, query),
                            )
                        },
                        onClearSearch = {
                            state = state.copy(search = "", entries = fullEntries)
                        },
                        onFollowChange = { state = state.copy(follow = it) },
                        onClear = {},
                        onCopyLine = {},
                        onShare = {},
                        onDismissMessage = {},
                        onRetry = {},
                    ),
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag(LogsTags.SEARCH_TOGGLE).assertIsDisplayed().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(LogsTags.SEARCH).assertIsDisplayed().assertIsFocused()
        rule.onNodeWithTag(LogsTags.SEARCH).performTextReplacement("token")
        rule.waitForIdle()

        rule.onNodeWithTag(LogsTags.SEARCH).assertIsDisplayed().assertIsFocused()
        rule.onNodeWithTag(LogsTags.SEARCH_TOGGLE).assertIsDisplayed().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(LogsTags.SEARCH).assertDoesNotExist()
        assertTrue(state.search.isEmpty())
    }

    @Test
    fun resumingFollowScrollsAPausedConsoleToTheNewestEntry() {
        val fullEntries = consoleEntries(40)
        var state by mutableStateOf(
            LogsUiState(
                loading = false,
                entries = fullEntries,
                follow = false,
                health = LogsHealth(
                    errors = 0,
                    warnings = 0,
                    entries = fullEntries.size,
                    latest = fullEntries.last().time,
                ),
            ),
        )
        rule.setContent {
            KumihoTheme(
                colors = PaletteMapping.fromJson(
                    dev.benyamin.kumiho.go.mobile.Mobile.palette(
                        ThemeId.LIGHT.id,
                        KumihoAccent.BLUE.id,
                    ),
                    ThemeId.LIGHT,
                    KumihoAccent.BLUE,
                ),
            ) {
                LogsScreen(
                    state = state,
                    actions = LogsActions(
                        onLevelSelected = {},
                        onSearchChange = {},
                        onClearSearch = {},
                        onFollowChange = { state = state.copy(follow = it) },
                        onClear = {},
                        onCopyLine = {},
                        onShare = {},
                        onDismissMessage = {},
                        onRetry = {},
                    ),
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("connected 40").assertDoesNotExist()
        rule.onNodeWithTag(LogsTags.FOLLOW).performClick()
        rule.waitForIdle()

        rule.onNodeWithTag(LogsTags.FOLLOW_STATE, useUnmergedTree = true)
            .assertTextEquals("Following")
        rule.onNodeWithText("connected 40").assertIsDisplayed()
    }

    @Test
    fun draggingTheConsolePausesFollow() {
        val fullEntries = consoleEntries(40)
        var state by mutableStateOf(
            LogsUiState(
                loading = false,
                entries = fullEntries,
                health = LogsHealth(
                    errors = 0,
                    warnings = 0,
                    entries = fullEntries.size,
                    latest = fullEntries.last().time,
                ),
            ),
        )
        rule.setContent {
            KumihoTheme(
                colors = PaletteMapping.fromJson(
                    dev.benyamin.kumiho.go.mobile.Mobile.palette(
                        ThemeId.LIGHT.id,
                        KumihoAccent.BLUE.id,
                    ),
                    ThemeId.LIGHT,
                    KumihoAccent.BLUE,
                ),
            ) {
                LogsScreen(
                    state = state,
                    actions = LogsActions(
                        onLevelSelected = {},
                        onSearchChange = {},
                        onClearSearch = {},
                        onFollowChange = { state = state.copy(follow = it) },
                        onClear = {},
                        onCopyLine = {},
                        onShare = {},
                        onDismissMessage = {},
                        onRetry = {},
                    ),
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag(LogsTags.LIST).performTouchInput { swipeDown() }
        rule.waitForIdle()

        rule.onNodeWithTag(LogsTags.FOLLOW_STATE, useUnmergedTree = true)
            .assertTextEquals("Paused")
    }

    private companion object {
        fun consoleEntries(count: Int): List<LogEntry> = (1..count).map { index ->
            LogEntry(
                time = Instant.parse("2026-10-22T12:00:00Z").plusSeconds(index.toLong()),
                level = LogLevel.INFO,
                tag = "net",
                message = "connected $index",
            )
        }

        val ENTRIES = listOf(
            LogEntry(
                time = Instant.parse("2026-10-22T12:00:01Z"),
                level = LogLevel.DEBUG,
                tag = "net",
                message = "connected",
            ),
            LogEntry(
                time = Instant.parse("2026-10-22T12:00:02Z"),
                level = LogLevel.ERROR,
                tag = "auth",
                message = "token rejected",
            ),
        )
    }
}
