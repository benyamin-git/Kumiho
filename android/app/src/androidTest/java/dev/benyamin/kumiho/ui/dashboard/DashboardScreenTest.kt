package dev.benyamin.kumiho.ui.dashboard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.engine.ByteCounters
import dev.benyamin.kumiho.engine.ByteRates
import dev.benyamin.kumiho.engine.City
import dev.benyamin.kumiho.engine.Country
import dev.benyamin.kumiho.engine.EngineStatus
import dev.benyamin.kumiho.engine.Quota
import dev.benyamin.kumiho.engine.Server
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoColors
import dev.benyamin.kumiho.ui.theme.KumihoTheme
import dev.benyamin.kumiho.ui.theme.PaletteMapping
import dev.benyamin.kumiho.ui.theme.ThemeId
import dev.benyamin.kumiho.vpn.ServiceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The Ledger dashboard as the user sees it: the real Compose hierarchy in the
 * real palette, with fake state. The status header, compact power control, live
 * rates, fact panel, bottom actions, notice row, permission phase, options sheet
 * and lockdown explanation are asserted through the stable dashboard tags, never
 * through a sentence that copy could change.
 *
 * Only the state and the callbacks are fake; there is no engine, no service and
 * no gomobile call in this test.
 */
class DashboardScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()

    private fun show(state: DashboardState) {
        rule.setContent {
            KumihoTheme(colors = palette(ThemeId.LIGHT)) {
                DashboardScreen(state = state, actions = actions())
            }
        }
        rule.waitForIdle()
    }

    // ---- the connected dashboard ----------------------------------------

    @Test
    fun theConnectedLedgerShowsEveryRealFact() {
        show(connectedState())

        rule.onNodeWithTag(DashboardTags.SCREEN).assertExists()
        rule.onNodeWithTag(DashboardTags.GLASS_RATES).assertExists()
        rule.onNodeWithTag(DashboardTags.POWER).assertExists()
        rule.onNodeWithTag(DashboardTags.STATE_WORD).assertExists()
        rule.onNodeWithText(text(R.string.dashboard_state_connected)).assertExists()

        rule.onNodeWithTag(DashboardTags.LEDGER).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_SERVER).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_DOWNLOAD).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_UPLOAD).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_EXIT).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_SESSION).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_DNS).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_IPV6).assertExists()
        rule.onNodeWithText("Details").assertDoesNotExist()

        // The header names the location once; the ledger does not repeat it.
        rule.onNodeWithText("United States").assertExists()
        rule.onNodeWithText("New York").assertExists()
        // The host and addresses are wrapped in bidi isolation; the invisible
        // controls must not hide the visible value from the assertion.
        rule.onNodeWithText("edge.example.net:443", substring = true).assertExists()
        rule.onNodeWithText("203.0.113.7", substring = true).assertExists()
        rule.onNodeWithText("10.8.0.2", substring = true).assertExists()
        rule.onNodeWithText(text(R.string.dashboard_ipv6_blackholed)).assertExists()
        rule.onNodeWithText("12.3 MiB").assertExists()
        rule.onNodeWithText("45.6 MiB").assertExists()
        rule.onNodeWithText("3.4").assertExists()
        rule.onNodeWithText("1.2").assertExists()
        rule.onAllNodesWithText("MiB/s", substring = true).assertCountEquals(2)
    }

    @Test
    fun theConnectionFactsStackVertically() {
        show(connectedState())

        rule.onNodeWithTag(DashboardTags.LEDGER).performScrollTo()
        rule.waitForIdle()
        val ledger = rule.onNodeWithTag(DashboardTags.LEDGER).fetchSemanticsNode().boundsInRoot
        val exit = rule.onNodeWithTag(DashboardTags.CARD_EXIT).fetchSemanticsNode().boundsInRoot
        val dns = rule.onNodeWithTag(DashboardTags.CARD_DNS).fetchSemanticsNode().boundsInRoot
        val ipv6 = rule.onNodeWithTag(DashboardTags.CARD_IPV6).fetchSemanticsNode().boundsInRoot

        assertTrue("Exit IP fills the card width", exit.width > ledger.width * 0.8f)
        assertTrue("DNS fills the card width", dns.width > ledger.width * 0.8f)
        assertTrue("IPv6 fills the card width", ipv6.width > ledger.width * 0.8f)
        assertTrue("Exit IP sits above DNS", exit.bottom <= dns.top)
        assertTrue("DNS sits above IPv6", dns.bottom <= ipv6.top)
    }

    @Test
    fun theSinglePowerControlIsPinnedAboveTheBottomNavigation() {
        show(connectedState())

        val screen = rule.onNodeWithTag(DashboardTags.SCREEN).fetchSemanticsNode().boundsInRoot
        val power = rule.onNodeWithTag(DashboardTags.POWER).fetchSemanticsNode().boundsInRoot

        assertTrue(
            "the single power control must sit in the lower half of the screen",
            power.center.y > screen.center.y,
        )
        assertTrue(
            "the power control spans the thumb-reachable action width",
            power.width > screen.width * 0.8f,
        )
        rule.onNodeWithTag(DashboardTags.CONNECT_OPTIONS).assertDoesNotExist()
    }

    @Test
    fun thePowerControlIsTheDisconnectActionWhenConnected() {
        show(connectedState())

        rule.onNodeWithTag(DashboardTags.POWER).performClick()

        assertEquals(listOf("power"), calls)
    }

    @Test
    fun thePinnedActionIsTheOnlyPowerControlAndNoChangeLocationExists() {
        show(connectedState())

        rule.onNodeWithTag(DashboardTags.POWER).performClick()
        assertEquals(listOf("power"), calls)

        rule.onNodeWithTag(DashboardTags.CONNECT_OPTIONS).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.dashboard_change_location)).assertDoesNotExist()
    }

    @Test
    fun aDisconnectedLedgerOffersConnectAtTheBottom() {
        show(
            DashboardState.fromService(snapshot(state = STATE_IDLE))
                .copy(locations = LocationLoad.Ready(COUNTRIES)),
        )

        rule.onNodeWithTag(DashboardTags.POWER).performClick()

        assertEquals(listOf("power"), calls)
    }

    @Test
    fun aDisconnectedLedgerKeepsThePanelsWithHonestPlaceholders() {
        show(
            DashboardState.fromService(snapshot(state = STATE_IDLE))
                .copy(locations = LocationLoad.Ready(COUNTRIES)),
        )

        rule.onNodeWithTag(DashboardTags.GLASS_RATES).assertExists()
        rule.onNodeWithTag(DashboardTags.LEDGER).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_LOCATION).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_SERVER).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_DOWNLOAD).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_UPLOAD).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_EXIT).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_SESSION).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_DNS).assertExists()
        rule.onNodeWithTag(DashboardTags.CARD_IPV6).assertExists()
        rule.onNodeWithText(text(R.string.dashboard_traffic_waiting)).assertExists()
        rule.onAllNodesWithText(text(R.string.dashboard_location_recommended))
            .assertCountEquals(1)
    }

    @Test
    fun aLoadingDashboardShowsNoFakeFacts() {
        show(DashboardState(phase = DashboardPhase.LOADING))

        rule.onNodeWithText(text(R.string.dashboard_state_loading)).assertExists()
        rule.onNodeWithTag(DashboardTags.GLASS_RATES).assertExists()
        rule.onNodeWithTag(DashboardTags.LEDGER).assertExists()
        rule.onNodeWithText("edge.example.net:443", substring = true).assertDoesNotExist()
        rule.onNodeWithText("203.0.113.7", substring = true).assertDoesNotExist()
        rule.onNodeWithText("3.4").assertDoesNotExist()
    }

    @Test
    fun aProxyOnlySessionIsAnHonestBadgeNotATunnel() {
        show(
            DashboardState.fromService(
                snapshot(state = STATE_PROXY_ONLY).copy(status = status(state = STATE_PROXY_ONLY)),
            ).copy(locations = LocationLoad.Ready(COUNTRIES)),
        )

        rule.onNodeWithText(text(R.string.dashboard_state_proxy_only)).assertExists()
        rule.onNodeWithText(text(R.string.dashboard_proxy_only_chip)).assertExists()
    }

    // ---- notice ----------------------------------------------------------

    @Test
    fun aNoticeOffersExactlyItsOwnRetryAndADismiss() {
        show(
            connectedState().copy(
                notice = DashboardNotice.statusRefreshFailed("the engine did not answer"),
            ),
        )

        rule.onNodeWithTag(DashboardTags.NOTICE).assertExists()
        rule.onNodeWithText(text(R.string.dashboard_message_refresh_failed)).assertExists()
        rule.onNodeWithText("The engine did not answer").assertExists()

        rule.onNodeWithTag(DashboardTags.NOTICE_ACTION).performClick()
        rule.onNodeWithTag(DashboardTags.NOTICE_DISMISS).performClick()

        assertEquals(listOf("retry", "dismiss"), calls)
    }

    @Test
    fun aNoticeWithoutAnActionHasNoRetryButton() {
        show(
            connectedState().copy(notice = DashboardNotice.signInRequired()),
        )

        rule.onNodeWithTag(DashboardTags.NOTICE).assertExists()
        rule.onNodeWithTag(DashboardTags.NOTICE_ACTION).assertDoesNotExist()
        rule.onNodeWithTag(DashboardTags.NOTICE_DISMISS).assertExists()
    }

    @Test
    fun theConnectingPhaseOffersAnExplicitCancel() {
        show(DashboardState.fromService(snapshot(state = STATE_CONNECTING)))

        rule.onNodeWithText(text(R.string.dashboard_cancel_connect)).assertExists()
        rule.onNodeWithTag(DashboardTags.POWER).performClick()
        assertEquals(listOf("power"), calls)
    }

    @Test
    fun aConnectingHeroDoesNotLabelThePendingTargetSaved() {
        show(
            DashboardState.fromService(
                snapshot(state = STATE_CONNECTING, location = "us"),
            ).copy(locations = LocationLoad.Ready(COUNTRIES)),
        )

        rule.onNodeWithText(text(R.string.dashboard_saved_location)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.dashboard_cancel_connect)).assertExists()
    }

    @Test
    fun aConnectedHeroWithoutRatesWaitsHonestly() {
        val connected = connectedState()
        show(connected.copy(status = connected.status?.copy(rates = null)))

        rule.onNodeWithText(text(R.string.dashboard_traffic_live)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.dashboard_traffic_offline)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.dashboard_traffic_waiting)).assertDoesNotExist()
    }

    // ---- permission ------------------------------------------------------

    @Test
    fun thePermissionPhaseAsksThePowerControlForConsent() {
        show(
            DashboardState.fromService(
                snapshot(state = STATE_IDLE, permissionNeeded = true),
            ),
        )

        rule.onNodeWithText(text(R.string.dashboard_state_permission_needed)).assertExists()
        rule.onNodeWithTag(DashboardTags.POWER).performClick()
        assertEquals(listOf("power"), calls)
    }

    @Test
    fun aDeniedPermissionNoticeOffersTheConsentDialogAgain() {
        show(connectedState().copy(notice = DashboardNotice.permissionDenied()))

        rule.onNodeWithTag(DashboardTags.NOTICE_ACTION).performClick()
        assertEquals(listOf("retry"), calls)
    }

    // ---- removed options sheet ------------------------------------------

    @Test
    fun theOldOptionsSheetIsNeverRenderedEvenWhenStateStillCarriesIt() {
        show(
            connectedState().copy(
                options = ConnectOptionsState(open = true, choice = LocationChoice.Saved),
                locations = LocationLoad.Ready(COUNTRIES),
            ),
        )

        rule.onNodeWithTag(DashboardTags.SHEET).assertDoesNotExist()
        rule.onNodeWithTag(DashboardTags.SHEET_CONTENT).assertDoesNotExist()
        rule.onNodeWithTag(DashboardTags.SHEET_CONNECT).assertDoesNotExist()
        rule.onNodeWithTag(DashboardTags.PICKER_SAVED).assertDoesNotExist()
        rule.onNodeWithTag(DashboardTags.PICKER_RECOMMENDED).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.dashboard_options_disconnect_first)).assertDoesNotExist()
        rule.onNodeWithTag(DashboardTags.POWER).assertExists()
    }

    // ---- lockdown --------------------------------------------------------

    @Test
    fun theLockdownDialogKeepsTheTunnelUnlessConfirmed() {
        show(connectedState().copy(lockdownPrompt = true))

        rule.onNodeWithTag(DashboardTags.LOCKDOWN_DIALOG).assertExists()
        rule.onNodeWithTag(DashboardTags.LOCKDOWN_CANCEL).performClick()

        assertEquals(listOf("cancel-lockdown"), calls)
    }

    @Test
    fun theLockdownDialogCanConfirmTheDisconnect() {
        show(connectedState().copy(lockdownPrompt = true))

        rule.onNodeWithTag(DashboardTags.LOCKDOWN_CONFIRM).performClick()

        assertEquals(listOf("confirm-lockdown"), calls)
    }

    @Test
    fun theLockdownDialogExplainsTheOsRestartAndOpensVpnSettings() {
        show(connectedState().copy(lockdownPrompt = true))

        rule.onNodeWithText(text(R.string.dashboard_lockdown_text)).assertExists()
        rule.onNodeWithTag(DashboardTags.LOCKDOWN_VPN_SETTINGS).performClick()

        assertEquals(listOf("vpn-settings"), calls)
    }

    // ---- helpers ---------------------------------------------------------

    private fun actions() = DashboardActions(
        onPower = { calls += "power" },
        onOpenOptions = { calls += "open-options" },
        onCloseOptions = { calls += "close-options" },
        onSelectRecommended = { calls += "recommended" },
        onSelectSaved = { calls += "saved" },
        onToggleCountry = { calls += "toggle-country-$it" },
        onSelectCity = { country, city -> calls += "city-$country-$city" },
        onToggleProxyOnly = { calls += "proxy-only" },
        onConnectFromOptions = { calls += "connect" },
        onReloadLocations = { calls += "reload" },
        onOpenVpnSettings = { calls += "vpn-settings" },
        onConfirmLockdownDisconnect = { calls += "confirm-lockdown" },
        onCancelLockdown = { calls += "cancel-lockdown" },
        onDismissNotice = { calls += "dismiss" },
        onRetryNotice = { calls += "retry" },
    )

    private fun text(id: Int): String = rule.activity.getString(id)

    private fun connectedState(): DashboardState = DashboardState.fromService(
        ServiceState(
            binding = true,
            engineReady = true,
            status = status(
                state = STATE_CONNECTED,
                location = "us",
                server = "edge.example.net:443",
                exitIp = "203.0.113.7",
            ),
        ),
    ).copy(locations = LocationLoad.Ready(COUNTRIES))

    private fun snapshot(
        state: String,
        permissionNeeded: Boolean = false,
        location: String? = null,
    ) = ServiceState(
        binding = true,
        engineReady = true,
        status = status(state = state, location = location),
        permissionNeeded = permissionNeeded,
    )

    private fun status(
        state: String,
        location: String? = null,
        server: String? = null,
        exitIp: String? = null,
    ) = EngineStatus(
        state = state,
        authenticated = true,
        email = "user@example.com",
        since = System.currentTimeMillis() / 1000 - 3_600,
        tokenExpires = 0L,
        passExpires = 0L,
        killSwitch = true,
        autoconnect = true,
        location = location,
        server = server,
        proxyOnly = state == STATE_PROXY_ONLY,
        quota = if (state == STATE_CONNECTED) {
            Quota(limit = 50L * GIB, remaining = 13_207_024_436L, reset = 1_792_000_000L)
        } else {
            null
        },
        dns = "10.8.0.2",
        ipv6 = "blackholed",
        exitIp = exitIp,
        exitCountry = if (exitIp == null) null else "Netherlands",
        totals = if (state == STATE_CONNECTED) {
            ByteCounters(up = 12_897_485L, down = 47_817_523L)
        } else {
            null
        },
        rates = if (state == STATE_CONNECTED) {
            ByteRates(up = 1.2 * MIB, down = 3.4 * MIB)
        } else {
            null
        },
    )

    private fun palette(theme: ThemeId): KumihoColors = PaletteMapping.fromJson(
        dev.benyamin.kumiho.go.mobile.Mobile.palette(theme.id, KumihoAccent.BLUE.id),
        theme,
        KumihoAccent.BLUE,
    )

    private companion object {
        const val STATE_IDLE = "IDLE"
        const val STATE_CONNECTED = "CONNECTED"
        const val STATE_PROXY_ONLY = "PROXY_ONLY"
        const val STATE_CONNECTING = "CONNECTING"

        const val GIB = 1024L * 1024L * 1024L
        const val MIB = 1024.0 * 1024.0

        val SERVER = Server(
            hostname = "edge.example.net",
            port = 443,
            quarantined = false,
            protocols = emptyList(),
        )

        val COUNTRIES = listOf(
            Country(
                code = "us",
                name = "United States",
                cities = listOf(
                    City(
                        code = "nyc",
                        name = "New York",
                        servers = listOf(SERVER),
                    ),
                ),
            ),
            Country(
                code = "de",
                name = "Germany",
                cities = listOf(City(code = "ber", name = "Berlin", servers = emptyList())),
            ),
        )
    }
}
