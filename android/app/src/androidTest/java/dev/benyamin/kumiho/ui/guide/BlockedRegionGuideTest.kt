package dev.benyamin.kumiho.ui.guide

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.engine.EngineStatus
import dev.benyamin.kumiho.engine.RegionCheck
import dev.benyamin.kumiho.engine.RegionHost
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoTheme
import dev.benyamin.kumiho.ui.theme.PaletteMapping
import dev.benyamin.kumiho.ui.theme.ThemeId
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The stateless guide stack: hero states, network hosts and both fallbacks. */
class BlockedRegionGuideTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()

    private fun show(state: BlockedRegionGuideState, phoneSheet: Boolean = false) {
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
                BlockedRegionGuideContent(
                    state = state,
                    actions = BlockedRegionGuideActions(
                        onClose = { calls += "close" },
                        onRecheck = { calls += "recheck" },
                        onPrepare = { calls += "prepare" },
                        onConnect = { calls += "connect" },
                        onRelayUrlChange = {},
                        onSaveRelayUrl = { calls += "save-url" },
                        onRelayTokenChange = {},
                        onSaveRelayToken = { calls += "save-token" },
                        onTestRelay = { calls += "test-relay" },
                    ),
                    phoneSheet = phoneSheet,
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun theHeroShowsTheCountdownAndOnlyTheLiveActions() {
        show(readyState())

        rule.onNodeWithTag("guide_hero").assertIsDisplayed()
        rule.onNodeWithTag("guide_pass").assertIsDisplayed()
        rule.onNodeWithTag("guide_pass_countdown").assertIsDisplayed()
        rule.onNodeWithTag("guide_connect").performClick()
        rule.onNodeWithTag("guide_prepare").performClick()
        rule.onNodeWithTag("guide_close").performClick()
        rule.waitForIdle()

        assertTrue(calls.contains("connect"))
        assertTrue(calls.contains("prepare"))
        assertTrue(calls.contains("close"))
        rule.onNodeWithTag("guide_dashboard").assertDoesNotExist()
    }

    @Test
    fun theNetworkCardListsEveryHostAndTheBrowserCaveat() {
        show(readyState().copy(checking = false))

        HOSTS.forEach { host ->
            rule.onNodeWithTag("guide_host_$host").assertExists()
        }
        rule.onNodeWithTag("guide_browser_caveat").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("guide_recheck").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(calls.contains("recheck"))
    }

    @Test
    fun optionsStartCollapsedAndExpandWithTheDpadFocusedHeader() {
        show(readyState().copy(checking = false))

        rule.onNodeWithText(rule.activity.getString(R.string.guide_option_one))
            .performScrollTo()
            .assertIsDisplayed()
        rule.onNodeWithText("Turn on your other VPN.", substring = true).assertDoesNotExist()
        rule.onNodeWithText("RELAY URL").assertDoesNotExist()

        rule.onNodeWithText(rule.activity.getString(R.string.guide_option_two))
            .performScrollTo()
            .performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Turn on your other VPN.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()

        rule.onNodeWithText(rule.activity.getString(R.string.guide_option_three))
            .performScrollTo()
            .performClick()
        rule.waitForIdle()

        rule.onNodeWithText("RELAY URL").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Save URL").performScrollTo().performClick()
        rule.onNodeWithText("Test relay").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(calls.contains("save-url"))
        assertTrue(calls.contains("test-relay"))
    }

    @Test
    fun fullScreenGuideHasNoSheetChrome() {
        show(readyState(), phoneSheet = false)

        rule.onNodeWithTag("guide_screen").assertIsDisplayed()
        rule.onNodeWithTag("guide_sheet").assertDoesNotExist()
    }

    @Test
    fun signedOutUsesTheSignInHeroAndDisablesNoAction() {
        show(
            BlockedRegionGuideState(
                status = readyState().status?.copy(authenticated = false),
                checking = false,
                check = check(),
            ),
        )

        rule.onNodeWithText("Sign in to continue").assertIsDisplayed()
        rule.onNodeWithTag("guide_prepare").assertIsDisplayed()
        rule.onNodeWithTag("guide_connect").assertDoesNotExist()
    }

    @Test
    fun anExpiredPassOffersPrepareAgain() {
        show(
            readyState().copy(
                remainingSeconds = 0,
                status = readyState().status?.copy(passExpires = 1L),
                checking = false,
                check = check(),
            ),
        )

        rule.onNodeWithText("The pass expired").assertIsDisplayed()
        rule.onNodeWithTag("guide_prepare").assertIsDisplayed()
        rule.onNodeWithTag("guide_connect").assertDoesNotExist()
    }

    @Test
    fun phoneSheetShowsThePreparedOptionOnlyWhenThePassIsReady() {
        show(readyState(), phoneSheet = true)

        rule.onNodeWithTag("guide_sheet").assertIsDisplayed()
        rule.onNodeWithTag("guide_connect").assertExists()
        rule.onNodeWithText("Selected").assertExists()
        rule.onNodeWithText("Prepared. The server list, profile and pass are ready.").assertExists()
    }

    @Test
    fun phoneSheetWithoutAPassShowsTheStepsInsteadOfPrepared() {
        show(
            readyState().copy(
                remainingSeconds = 0,
                status = readyState().status?.copy(passExpires = 0L),
            ),
            phoneSheet = true,
        )

        rule.onNodeWithText("Selected").assertDoesNotExist()
        rule.onNodeWithText("Prepared. The server list, profile and pass are ready.").assertDoesNotExist()
        rule.onAllNodesWithText("Choose Prepare.", substring = true).onFirst().assertExists()
        rule.onNodeWithTag("guide_prepare").assertExists()
        rule.onNodeWithTag("guide_connect").assertDoesNotExist()
    }

    @Test
    fun phoneSheetExpiredPassShowsStepsNotPrepared() {
        show(
            readyState().copy(
                remainingSeconds = 0,
                status = readyState().status?.copy(passExpires = 1L),
            ),
            phoneSheet = true,
        )

        rule.onNodeWithText("The pass expired").assertExists()
        rule.onNodeWithText("Selected").assertDoesNotExist()
        rule.onNodeWithText("Prepared. The server list, profile and pass are ready.").assertDoesNotExist()
        rule.onNodeWithText("Choose Prepare.", substring = true).assertExists()
        rule.onNodeWithTag("guide_prepare").assertExists()
        rule.onNodeWithTag("guide_connect").assertDoesNotExist()
    }

    @Test
    fun phoneSheetSignedOutShowsStepsNotPrepared() {
        show(
            readyState().copy(
                remainingSeconds = 0,
                status = readyState().status?.copy(authenticated = false, passExpires = 0L),
            ),
            phoneSheet = true,
        )

        rule.onNodeWithText("Sign in to continue").assertExists()
        rule.onNodeWithText("Selected").assertDoesNotExist()
        rule.onNodeWithText("Prepared. The server list, profile and pass are ready.").assertDoesNotExist()
        rule.onNodeWithText("Sign in to Kumiho", substring = true).assertExists()
        rule.onNodeWithTag("guide_prepare").assertExists()
        rule.onNodeWithTag("guide_connect").assertDoesNotExist()
    }

    private fun readyState() = BlockedRegionGuideState(
        check = check(),
        checking = false,
        status = EngineStatus(
            state = "IDLE",
            authenticated = true,
            email = "user@example.com",
            since = 0,
            tokenExpires = 0,
            passExpires = 1_900_000_000L,
            killSwitch = false,
            autoconnect = false,
            location = null,
            server = null,
            proxyOnly = false,
            quota = null,
            dns = null,
            ipv6 = null,
            exitIp = null,
            exitCountry = null,
            totals = null,
            rates = null,
        ),
        remainingSeconds = 300,
    )

    private fun check() = RegionCheck(
        hosts = HOSTS.map { RegionHost(host = it, status = "reachable", detail = null) },
        blocked = emptyList(),
        browserBlocked = false,
        relayConfigured = false,
    )

    private companion object {
        val HOSTS = listOf(
            "accounts.firefox.com",
            "api.accounts.firefox.com",
            "oauth.accounts.firefox.com",
            "profile.accounts.firefox.com",
            "guardian.prod.mozaws.net",
            "fpn.firefox.com",
        )
    }
}
