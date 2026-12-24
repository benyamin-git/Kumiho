package dev.benyamin.kumiho.tv

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import dev.benyamin.kumiho.engine.ByteCounters
import dev.benyamin.kumiho.engine.ByteRates
import dev.benyamin.kumiho.engine.City
import dev.benyamin.kumiho.engine.Country
import dev.benyamin.kumiho.engine.EngineStatus
import dev.benyamin.kumiho.engine.Quota
import dev.benyamin.kumiho.go.mobile.Mobile
import dev.benyamin.kumiho.ui.dashboard.DashboardActions
import dev.benyamin.kumiho.ui.dashboard.DashboardPhase
import dev.benyamin.kumiho.ui.dashboard.DashboardScreen
import dev.benyamin.kumiho.ui.dashboard.DashboardState
import dev.benyamin.kumiho.ui.dashboard.DashboardTags
import dev.benyamin.kumiho.ui.dashboard.LocationLoad
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoColors
import dev.benyamin.kumiho.ui.theme.PaletteMapping
import dev.benyamin.kumiho.ui.theme.ThemeId
import dev.benyamin.kumiho.ui.tv.theme.TvKumihoTheme
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/**
 * The TV dashboard renders the same Ledger screen as the phone: the hero
 * panel, live rates, connection facts and the one pinned power action, with no
 * separate options sheet or Change location control. TV only; skipped on a
 * phone emulator.
 */
class TvDashboardTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun palette(): KumihoColors = PaletteMapping.fromJson(
        Mobile.palette(ThemeId.DARK.id, KumihoAccent.BLUE.id),
        ThemeId.DARK,
        KumihoAccent.BLUE,
    )

    private fun status(): EngineStatus = EngineStatus(
        state = "CONNECTED",
        authenticated = true,
        email = "user@example.com",
        since = System.currentTimeMillis() / 1000 - 125,
        tokenExpires = 0,
        passExpires = 0,
        killSwitch = true,
        autoconnect = false,
        location = "gb",
        server = "lon1.example.net:443",
        proxyOnly = false,
        quota = Quota(limit = 50L * GIB, remaining = 12L * GIB, reset = 1_800_000_000L),
        dns = "10.8.0.1",
        ipv6 = "blackholed",
        exitIp = "203.0.113.7",
        exitCountry = "United Kingdom",
        totals = ByteCounters(up = 100L * MIB_LONG, down = 250L * MIB_LONG),
        rates = ByteRates(up = 1.2 * MIB, down = 3.4 * MIB),
    )

    private fun actions(): DashboardActions = DashboardActions(
        onPower = {},
        onOpenOptions = {},
        onCloseOptions = {},
        onSelectRecommended = {},
        onSelectSaved = {},
        onToggleCountry = {},
        onSelectCity = { _, _ -> },
        onToggleProxyOnly = {},
        onConnectFromOptions = {},
        onReloadLocations = {},
        onOpenVpnSettings = {},
        onConfirmLockdownDisconnect = {},
        onCancelLockdown = {},
        onDismissNotice = {},
        onRetryNotice = {},
    )

    @Test
    fun connectedDashboardShowsTheRealFacts() {
        assumeTrue(TvEnvironment.isTelevision(rule.activity))
        val state = DashboardState(
            phase = DashboardPhase.CONNECTED,
            status = status(),
            locations = LocationLoad.Ready(
                listOf(
                    Country("gb", "United Kingdom", listOf(City("lon", "London", emptyList()))),
                ),
            ),
        )
        rule.setContent {
            TvKumihoTheme(palette()) {
                DashboardScreen(state = state, actions = actions())
            }
        }
        rule.onNodeWithTag(DashboardTags.POWER).assertIsDisplayed()
        rule.onNodeWithTag(DashboardTags.STATE_WORD).assertIsDisplayed()
        rule.onNodeWithTag(DashboardTags.CARD_LOCATION).assertExists()
        rule.onNodeWithTag(DashboardTags.GLASS_RATES).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_DOWNLOAD).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_UPLOAD).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_SESSION).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_SERVER).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_EXIT).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_DNS).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_IPV6).assertExists()
    }

    @Test
    fun theLedgerHasNoOptionsSheetOrChangeLocationControl() {
        assumeTrue(TvEnvironment.isTelevision(rule.activity))
        val state = DashboardState(phase = DashboardPhase.OFF)
        rule.setContent {
            TvKumihoTheme(palette()) {
                DashboardScreen(state = state, actions = actions())
            }
        }
        rule.onNodeWithTag(DashboardTags.CONNECT_OPTIONS).assertDoesNotExist()
        rule.onNodeWithTag(DashboardTags.SHEET).assertDoesNotExist()
    }

    @Test
    fun theOffDashboardKeepsItsShapeWithNoFakeFacts() {
        assumeTrue(TvEnvironment.isTelevision(rule.activity))
        val state = DashboardState(phase = DashboardPhase.OFF)
        rule.setContent {
            TvKumihoTheme(palette()) {
                DashboardScreen(state = state, actions = actions())
            }
        }
        rule.onNodeWithTag(DashboardTags.POWER).assertIsDisplayed()
        rule.onNodeWithTag(DashboardTags.STATE_WORD).assertIsDisplayed()
        rule.onNodeWithTag(DashboardTags.CARD_LOCATION).assertExists()
        rule.onNodeWithTag(DashboardTags.GLASS_RATES).assertExists()
        rule.onNodeWithTag(DashboardTags.LEDGER).assertExists()
        rule.onNodeWithText("203.0.113.7").assertDoesNotExist()
    }

    private companion object {
        const val GIB = 1024L * 1024L * 1024L
        const val MIB_LONG = 1024L * 1024L
        const val MIB = 1024.0 * 1024.0
    }
}
