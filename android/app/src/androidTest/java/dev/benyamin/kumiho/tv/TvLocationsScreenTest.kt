package dev.benyamin.kumiho.tv

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.engine.City
import dev.benyamin.kumiho.engine.Country
import dev.benyamin.kumiho.engine.Protocol
import dev.benyamin.kumiho.engine.Server
import dev.benyamin.kumiho.ui.i18n.BidiText
import dev.benyamin.kumiho.ui.locations.LocationTree
import dev.benyamin.kumiho.ui.locations.LocationsActions
import dev.benyamin.kumiho.ui.locations.LocationsScreen
import dev.benyamin.kumiho.ui.locations.LocationsState
import dev.benyamin.kumiho.ui.locations.LocationsTags
import dev.benyamin.kumiho.ui.locations.serverRowTag
import dev.benyamin.kumiho.ui.theme.ThemeId
import dev.benyamin.kumiho.ui.tv.theme.TvKumihoTheme
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The TV Locations surface as it is drawn from the shared phone screen: one
 * flat list of server cards, real flags, the selection summary, the matched
 * Refresh/Ping all toolbar and no search. TV only.
 */
class TvLocationsScreenTest : TvTestBase() {

    private val calls = mutableListOf<String>()

    private fun show(
        state: LocationsState = state(),
        actions: LocationsActions = actions(),
    ) {
        rule.setContent {
            TvKumihoTheme(palette(ThemeId.LIGHT)) {
                LocationsScreen(state = state, actions = actions)
            }
        }
        rule.waitForIdle()
    }

    private fun text(id: Int): String = rule.activity.getString(id)

    @Test
    fun theFlatLedgerShowsServerCardsAndTheSummary() {
        show()

        val first = rule.onNodeWithTag(serverRowTag("rec", "rec", AUTO_ADDRESS))
        first.assertIsDisplayed()
        first.assertHeightIsAtLeast(48.dp)
        first.assertTextContains(text(R.string.locations_recommended))
        rule.onNodeWithTag(LocationsTags.SUMMARY).assertIsDisplayed()
        rule.onNodeWithTag(LocationsTags.LIST).assertIsDisplayed()
        rule.onNodeWithTag(LocationsTags.COUNTS).assertExists()
    }

    @Test
    fun aRowHasTheTwoLineTextAndATapSelectsTheExactServer() {
        show()

        val tag = serverRowTag("us", "nyc", EDGE_ADDRESS)
        rule.onNodeWithTag(LocationsTags.LIST).performScrollToNode(hasTestTag(tag))
        val row = rule.onNodeWithTag(tag)
        row.assertTextContains("United\u00A0States · New\u00A0York")
        row.assertTextContains("edge.example.net:2499 · connect, quic")
        row.performClick()
        assertEquals(listOf("select-us-nyc-$EDGE_ADDRESS"), calls)
    }

    @Test
    fun theSelectedRowAndSummaryShowTheSelection() {
        show(
            state(
                selection = LocationTree.currentSelection(
                    COUNTRIES,
                    "us",
                    EDGE_ADDRESS,
                ),
            ),
        )

        val tag = serverRowTag("us", "nyc", EDGE_ADDRESS)
        rule.onNodeWithTag(LocationsTags.LIST).performScrollToNode(hasTestTag(tag))
        rule.onNodeWithTag(tag).assertIsSelected()
        rule.onNodeWithTag(LocationsTags.SUMMARY).assertIsDisplayed()
        rule.onNodeWithText("United\u00A0States\u00A0·\u00A0New\u00A0York").assertExists()
        rule
            .onNodeWithText(
                "${BidiText.isolateLtr(EDGE_ADDRESS)} · " +
                    BidiText.isolateLtr("connect, quic"),
            )
            .assertExists()
    }

    @Test
    fun thereIsNoSearchFieldOrSearchAction() {
        show()

        rule.onNodeWithTag(LocationsTags.SEARCH).assertDoesNotExist()
        rule.onNodeWithTag(LocationsTags.SEARCH_TOGGLE).assertDoesNotExist()
    }

    @Test
    fun refreshPingAllAndLockedFooterAreTheActions() {
        show()

        rule.onNodeWithTag(LocationsTags.REFRESH).assertIsEnabled().performClick()
        rule.onNodeWithTag(LocationsTags.PING_ALL).assertIsEnabled().performClick()
        assertEquals(listOf("refresh", "ping-all"), calls)

        rule.onNodeWithTag(LocationsTags.LIST)
            .performScrollToNode(hasTestTag(LocationsTags.LOCKED_TOGGLE))
        rule.onNodeWithTag(LocationsTags.LOCKED_TOGGLE).performClick()
        assertEquals(listOf("refresh", "ping-all", "toggle-locked"), calls)
    }

    private fun actions() = LocationsActions(
        onQueryChange = { calls += "query-$it" },
        onClearQuery = { calls += "clear" },
        onSelect = { country, city, server ->
            calls += "select-${country.code}-${city.code}-${LocationTree.connectTarget(server)}"
        },
        onRefresh = { calls += "refresh" },
        onRetryLoad = { calls += "retry-load" },
        onPingAll = { calls += "ping-all" },
        onDismissNotice = { calls += "dismiss" },
        onRetryNotice = { calls += "retry-notice" },
        onToggleLocked = { calls += "toggle-locked" },
    )

    private fun state(
        query: String = "",
        selection: dev.benyamin.kumiho.ui.locations.LocationSelection? = null,
    ) = LocationsState(
        loading = false,
        loaded = true,
        countries = COUNTRIES,
        query = query,
        selection = selection,
    )

    private companion object {
        const val EDGE_ADDRESS = "edge.example.net:2499"
        const val BER_ADDRESS = "ber.example.net:443"
        const val AUTO_ADDRESS = "auto.example.net:443"

        fun server(
            host: String,
            port: Int,
            protocols: List<String>,
        ) = Server(
            hostname = host,
            port = port,
            quarantined = false,
            protocols = protocols.map { Protocol(name = it, host = host, port = port, scheme = "https") },
        )

        val EDGE = server("edge.example.net", 2499, listOf("connect", "quic"))
        val BER = server("ber.example.net", 443, listOf("connect"))
        val AUTO = server("auto.example.net", 443, listOf("connect"))

        val COUNTRIES = listOf(
            Country("us", "United States", listOf(City("nyc", "New York", listOf(EDGE)))),
            Country("de", "Germany", listOf(City("ber", "Berlin", listOf(BER)))),
            Country("rec", "Recommended", listOf(City("rec", "Recommended", listOf(AUTO)))),
        )
    }
}
