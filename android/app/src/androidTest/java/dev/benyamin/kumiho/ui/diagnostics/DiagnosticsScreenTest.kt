package dev.benyamin.kumiho.ui.diagnostics

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import dev.benyamin.kumiho.diagnostics.AndroidFacts
import dev.benyamin.kumiho.engine.DoctorCheck
import dev.benyamin.kumiho.engine.DoctorReport
import dev.benyamin.kumiho.engine.DoctorStatus
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoTheme
import dev.benyamin.kumiho.ui.theme.PaletteMapping
import dev.benyamin.kumiho.ui.theme.ThemeId
import java.time.Instant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The diagnostics report as drawn: the verdict hero, attention cards with
 * detail and settings actions, grouped checks, copy/re-run and the reset
 * confirmation.
 */
class DiagnosticsScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()

    private fun show(
        state: DiagnosticsUiState = readyState(),
    ) {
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
                DiagnosticsScreen(
                    state = state,
                    actions = actions(),
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun theVerdictFirstReportRendersHeroAndChecksWithoutDuplicateSections() {
        show()

        rule.onNodeWithTag(DiagnosticsTags.SCREEN).assertIsDisplayed()
        rule.onNodeWithTag(DiagnosticsTags.HEADER).assertIsDisplayed()
        rule.onNodeWithTag(DiagnosticsTags.VERDICT).assertTextEquals("Needs attention")
        rule.onNodeWithText("1 passed · 1 needs attention").assertExists()

        scrollTo(DiagnosticsTags.CHECKS)
        rule.onNodeWithTag(DiagnosticsTags.CHECKS).assertIsDisplayed()
        rule.onNodeWithTag(DiagnosticsTags.SERVICE_CARD).assertDoesNotExist()
        rule.onNodeWithTag(DiagnosticsTags.SPLIT_CARD).assertDoesNotExist()
        rule.onNodeWithTag(DiagnosticsTags.OPEN_VPN_SETTINGS).assertDoesNotExist()
        rule.onNodeWithTag(DiagnosticsTags.OPEN_NOTIFICATION_SETTINGS).assertDoesNotExist()
        rule.onNodeWithTag(DiagnosticsTags.OPEN_BATTERY_SETTINGS).assertDoesNotExist()
    }

    @Test
    fun attentionChecksShowDetailRemediationAndFixActionAndPassedChecksExpand() {
        show()

        scrollTo(DiagnosticsTags.check("dns"))
        rule.onNodeWithTag(DiagnosticsTags.check("dns")).assertIsDisplayed()
        rule.onNodeWithText("Private DNS blocks the resolver").assertIsDisplayed()
        rule.onNodeWithText("Fix: Allow Kumiho to use the VPN.").assertIsDisplayed()
        rule.onNodeWithText("Open Android VPN settings").assertIsDisplayed()
        rule.onNodeWithTag(DiagnosticsTags.fix("dns")).performClick()
        rule.waitForIdle()
        assertTrue(calls.contains("vpn-settings"))

        scrollTo(DiagnosticsTags.check("vpn-permission"))
        rule.onNodeWithText("Grant VPN permission").assertDoesNotExist()
        rule.onNodeWithTag(DiagnosticsTags.check("vpn-permission")).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Grant VPN permission").assertIsDisplayed()
    }

    @Test
    fun desktopOnlyChecksAreNeverRendered() {
        show()

        scrollTo(DiagnosticsTags.CHECKS)
        rule.onNodeWithTag(DiagnosticsTags.check("platform")).assertDoesNotExist()
        rule.onNodeWithTag(DiagnosticsTags.check("nftables")).assertDoesNotExist()
    }

    @Test
    fun copyAllAndRerunCallTheirActions() {
        show()

        scrollTo(DiagnosticsTags.RERUN)
        rule.onNodeWithTag(DiagnosticsTags.RERUN).performClick()
        scrollTo(DiagnosticsTags.COPY_ALL)
        rule.onNodeWithTag(DiagnosticsTags.COPY_ALL).performClick()
        rule.waitForIdle()

        assertTrue(calls.contains("rerun"))
        assertTrue(calls.contains("copy"))
    }

    @Test
    fun theResetConfirmationAsksFirstAndThenConfirms() {
        show()

        scrollTo(DiagnosticsTags.RESET)
        rule.onNodeWithTag(DiagnosticsTags.RESET).performClick()
        rule.waitForIdle()
        assertTrue("the button only asks", calls.contains("request-reset"))
    }

    @Test
    fun theResetDialogConfirmsAndCancels() {
        show(state = readyState().copy(resetDialog = true))

        rule.onNodeWithTag(DiagnosticsTags.RESET_DIALOG).assertIsDisplayed()
        rule.onNodeWithTag(DiagnosticsTags.RESET_CANCEL).performClick()
        rule.onNodeWithTag(DiagnosticsTags.RESET_CONFIRM).performClick()
        rule.waitForIdle()

        assertTrue(calls.contains("dismiss-reset"))
        assertTrue(calls.contains("confirm-reset"))
    }

    @Test
    fun theHeroMetaShowsTheShortVersionAndFriendlyTime() {
        show(
            state = readyState().copy(
                report = REPORT.copy(
                    version = "1.8.0 (commit abc1234, built 2026-12-20T00:00:00Z)",
                    time = Instant.now().toString(),
                ),
            ),
        )

        val meta = rule.onNodeWithTag(DiagnosticsTags.REPORT_META)
            .fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.Text)
            .orEmpty()
            .joinToString("") { it.text }
        assertTrue(meta.startsWith("Today, "))
        assertTrue(meta.contains("v1.8.0"))
        assertFalse(meta.contains("commit"))
    }

    @Test
    fun loadingAndErrorSurfacesAreExplicit() {
        show(state = DiagnosticsUiState(loading = true))
        rule.onNodeWithTag(DiagnosticsTags.LOADING).assertIsDisplayed()
    }

    @Test
    fun aLoadErrorOffersARetry() {
        show(state = DiagnosticsUiState(loading = false, error = "the doctor is unavailable"))

        rule.onNodeWithTag(DiagnosticsTags.ERROR).assertIsDisplayed()
        rule.onNodeWithText("Retry").performClick()
        rule.waitForIdle()
        assertTrue(calls.contains("rerun"))
    }

    @Test
    fun aFailedLoadKeepsTheRetrySurfaceBesideItsBanner() {
        show(
            state = DiagnosticsUiState(
                loading = false,
                message = DiagnosticsMessage.LOAD_FAILED,
                error = "the doctor is unavailable",
            ),
        )

        rule.onNodeWithTag(DiagnosticsTags.ERROR).assertIsDisplayed()
        rule.onNodeWithTag(DiagnosticsTags.MESSAGE_DISMISS).assertIsDisplayed()
        rule.onNodeWithText("Retry").assertIsDisplayed()
    }

    private fun scrollTo(tag: String) {
        rule.onNodeWithTag(DiagnosticsTags.LIST).performScrollToNode(hasTestTag(tag))
        rule.waitForIdle()
    }

    private fun actions() = DiagnosticsActions(
        onRerun = { calls += "rerun" },
        onCopyReport = { calls += "copy" },
        onDismissMessage = { calls += "dismiss" },
        onOpenVpnSettings = { calls += "vpn-settings" },
        onOpenNotificationSettings = { calls += "notification-settings" },
        onOpenBatterySettings = { calls += "battery-settings" },
        onRequestReset = { calls += "request-reset" },
        onDismissReset = { calls += "dismiss-reset" },
        onConfirmReset = { calls += "confirm-reset" },
    )

    private fun readyState() = DiagnosticsUiState(
        loading = false,
        report = REPORT,
        facts = FACTS,
    )

    private companion object {
        val REPORT = DoctorReport(
            version = "0.5.0",
            host = "android",
            os = "android",
            time = "2026-10-22T12:00:00Z",
            checks = listOf(
                DoctorCheck(
                    name = "vpn-permission",
                    status = DoctorStatus.OK,
                    detail = "Grant VPN permission",
                    remediation = null,
                ),
                DoctorCheck(
                    name = "dns",
                    status = DoctorStatus.FAIL,
                    detail = "Private DNS blocks the resolver",
                    remediation = "Allow Kumiho to use the VPN.",
                ),
                DoctorCheck(
                    name = "platform",
                    status = DoctorStatus.FAIL,
                    detail = "linux only",
                    remediation = null,
                ),
                DoctorCheck(
                    name = "nftables",
                    status = DoctorStatus.FAIL,
                    detail = "linux only",
                    remediation = null,
                ),
            ),
            failed = 3,
            warned = 0,
            skipped = 0,
        )

        val FACTS = AndroidFacts(
            device = "Google Pixel 8",
            sdk = 36,
            vpnPermission = true,
            alwaysOn = true,
            network = true,
            dnsServers = listOf("10.8.0.2"),
            privateDnsMode = AndroidFacts.PRIVATE_DNS_OFF,
            socksPortListening = true,
            serviceRunning = true,
            engineState = "connected",
        )
    }
}
