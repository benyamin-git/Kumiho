package dev.benyamin.kumiho.ui.setup

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.semantics.getOrNull
import androidx.test.espresso.Espresso
import dev.benyamin.kumiho.engine.Accounts
import dev.benyamin.kumiho.engine.EngineStatus
import dev.benyamin.kumiho.engine.LoginState
import dev.benyamin.kumiho.engine.RegionCheck
import dev.benyamin.kumiho.ui.account.BrowserSignIn
import dev.benyamin.kumiho.ui.account.MozillaAccountWebViewTags
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoColors
import dev.benyamin.kumiho.ui.theme.KumihoTheme
import dev.benyamin.kumiho.ui.theme.PaletteMapping
import dev.benyamin.kumiho.ui.theme.ThemeId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The four-step setup as the user walks it: a real Compose hierarchy over the
 * fakes, so the required consent tick, the cleared password field, the
 * email-link wait with its Re-check action, the honest permission denial and
 * the finish/connect ordering are all asserted without a daemon.
 *
 * The palette is the real Go one for the emulator AAR; only the engine and the
 * Android permission facts are fakes.
 */
class SetupFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val engine = FakeSetupEngine()
    private val permissions = FakeSetupPermissions()
    private var persisted = 0
    private var connected = 0

    private fun show(): SetupViewModel {
        val viewModel = SetupViewModel(
            engine = engine,
            permissions = permissions,
            persistSetupComplete = { persisted++ },
            connectNow = { connected++ },
        )
        rule.setContent {
            KumihoTheme(colors = palette(ThemeId.LIGHT)) {
                SetupFlow(viewModel = viewModel)
            }
        }
        return viewModel
    }

    @Test
    fun allFourStepsWithADeniedPermissionStillFinish() {
        engine.onPassword = { password ->
            if (password == SECRET) {
                LoginState("password", EMAIL, null, null, "Invalid password")
            } else {
                LoginState("done", EMAIL, null, null, null)
            }
        }
        permissions.vpn = false
        permissions.notifications = false
        permissions.notificationsRuntimeRequired = true
        val viewModel = show()

        // Step 1: consent is required.
        rule.onNodeWithTag(SetupTags.CONSENT_STEP).assertExists()
        rule.onNodeWithTag(SetupTags.CONTINUE).assertIsNotEnabled()
        rule.onNodeWithTag(SetupTags.CONSENT_ACCEPT).performClick()
        rule.waitUntil(TIMEOUT) { viewModel.state.value.canContinue }
        rule.onNodeWithTag(SetupTags.CONTINUE).assertIsEnabled()
        rule.onNodeWithTag(SetupTags.CONTINUE).performClick()
        rule.waitUntil(TIMEOUT) { viewModel.state.value.step == SetupStep.SIGN_IN }

        // Step 2: email, then a password the engine rejects. The field is
        // empty the moment the submit is pressed, so the user's secret never
        // survives even a failed attempt.
        rule.onNodeWithTag(SetupTags.SIGN_IN_EMAIL).performTextInput(EMAIL)
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_EMAIL_SUBMIT)
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signIn.phase == SignInPhase.PASSWORD }
        rule.onNodeWithTag(SetupTags.SIGN_IN_PASSWORD).performTextInput(SECRET)
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_PASSWORD_SUBMIT)
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signIn.error != null }
        assertEquals("the password field must be cleared on submit", "", passwordText())
        assertEquals(SECRET, engine.passwordCalls.single())

        // A good password signs in; the wizard then lets the user continue.
        rule.onNodeWithTag(SetupTags.SIGN_IN_PASSWORD).performTextInput("hunter2")
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_PASSWORD_SUBMIT)
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signedIn }
        rule.waitForIdle()
        rule.onNodeWithTag(SetupTags.SIGN_IN_ACCOUNT).assertExists()
        rule.onNodeWithTag(SetupTags.CONTINUE).assertIsEnabled()
        rule.onNodeWithTag(SetupTags.CONTINUE).performClick()
        rule.waitUntil(TIMEOUT) { viewModel.state.value.step == SetupStep.PERMISSIONS }

        // Step 3: denied is reported honestly, and Continue is not blocked.
        rule.onNodeWithTag(SetupTags.PERMISSIONS_STEP).assertExists()
        rule.onNodeWithTag(SetupTags.PERMISSIONS_VPN_STATUS).assertExists()
        rule.onNodeWithTag(SetupTags.PERMISSIONS_NOTIFICATIONS_STATUS).assertExists()
        rule.onNodeWithTag(SetupTags.CONTINUE).assertIsEnabled()
        rule.onNodeWithTag(SetupTags.CONTINUE).performClick()
        rule.waitUntil(TIMEOUT) { viewModel.state.value.step == SetupStep.ALWAYS_ON }

        // Step 4: no VPN consent, so no Connect now; Finish still completes.
        rule.onNodeWithTag(SetupTags.ALWAYS_ON_STEP).assertExists()
        rule.onNodeWithTag(SetupTags.CONNECT_NOW).assertDoesNotExist()
        rule.onNodeWithTag(SetupTags.FINISH).performClick()
        rule.waitUntil(TIMEOUT) { persisted == 1 }
        assertEquals("a denied permission must not connect", 0, connected)
    }

    @Test
    fun browserWaitingCardPasteAndPasswordFallbackAreVisible() {
        var toggles = 0
        var submits = 0
        var password = 0
        rule.setContent {
            KumihoTheme(colors = palette(ThemeId.LIGHT)) {
                SignInStep(
                    state = SignInPaneState(),
                    notice = null,
                    browser = BrowserSignIn(
                        id = "setup-1",
                        url = "https://vpn.mozilla.org/api/v2/vpn/login/android?port=49152",
                    ),
                    browserPasteOpen = true,
                    browserPasteValue = "https://accounts.firefox.com/oauth/success/a2270f727f45f648?code=c&state=s",
                    browserPasteError = null,
                    browserPasteMessage = null,
                    browserSubmitting = false,
                    browserFallback = false,
                    onBrowser = {},
                    onOpenBrowser = {},
                    onToggleBrowserPaste = { toggles++ },
                    onBrowserPasteChange = {},
                    onBrowserPasteSubmit = { submits++ },
                    onUsePassword = { password++ },
                    onCancelBrowser = {},
                    onSubmitEmail = {},
                    onSubmitPassword = {},
                    onSubmitCode = {},
                    onSubmitCaptcha = {},
                    onCaptchaBrowser = {},
                    onRecheck = {},
                    onResendCode = {},
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag(SetupTags.SIGN_IN_BROWSER_WAITING).assertIsDisplayed()
        rule.onNodeWithTag(SetupTags.SIGN_IN_BROWSER_PASTE_FIELD).assertIsDisplayed()
        rule.onNodeWithTag(SetupTags.SIGN_IN_BROWSER_PASTE_TOGGLE).performClick()
        rule.onNodeWithTag(SetupTags.SIGN_IN_BROWSER_PASTE_SUBMIT).performClick()
        rule.onNodeWithTag(SetupTags.SIGN_IN_BROWSER_USE_PASSWORD).performClick()
        rule.waitForIdle()

        assertEquals(1, toggles)
        assertEquals(1, submits)
        assertEquals(1, password)
    }

    @Test
    fun firstRunBrowserWebViewComposesFromTheFlowAndCloses() {
        engine.loginStartResult = { _, _ ->
            LoginState(
                step = "browser",
                email = null,
                verificationMethod = null,
                verificationReason = null,
                error = null,
                method = "browser",
                url = "https://evil.example/signin",
                loginId = "setup-webview-1",
            )
        }
        val viewModel = show()
        walkToSignIn(viewModel)

        rule.onNodeWithTag(SetupTags.SIGN_IN_BROWSER).performScrollTo().performClick()
        rule.waitUntil(TIMEOUT) { viewModel.state.value.browserWebViewOpen }
        rule.waitForIdle()

        rule.onNodeWithTag(MozillaAccountWebViewTags.SCREEN).assertIsDisplayed()
        rule.onNodeWithTag(MozillaAccountWebViewTags.CLOSE).assertIsDisplayed()
        rule.onNodeWithTag(MozillaAccountWebViewTags.CLOSE).performClick()
        rule.waitUntil(TIMEOUT) { !viewModel.state.value.browserWebViewOpen }

        assertEquals(
            "closing the browser must keep the engine-owned flow",
            "setup-webview-1",
            viewModel.state.value.browser?.id,
        )
        rule.onNodeWithTag(MozillaAccountWebViewTags.SCREEN).assertDoesNotExist()
    }

    @Test
    fun theEmailLinkWaitsAndRecheckAsksAgain() {
        engine.onPassword = {
            LoginState("2fa", EMAIL, "email", null, null)
        }
        engine.onCode = { pendingLink() }
        val viewModel = show()
        walkToSignIn(viewModel)

        rule.onNodeWithTag(SetupTags.SIGN_IN_EMAIL).performTextInput(EMAIL)
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_EMAIL_SUBMIT)
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signIn.phase == SignInPhase.PASSWORD }
        rule.onNodeWithTag(SetupTags.SIGN_IN_PASSWORD).performTextInput("hunter2")
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_PASSWORD_SUBMIT)
        rule.waitUntil(TIMEOUT) {
            viewModel.state.value.signIn.phase == SignInPhase.EMAIL_LINK_WAITING
        }

        rule.onNodeWithTag(SetupTags.SIGN_IN_WAITING).assertExists()
        rule.onNodeWithTag(SetupTags.SIGN_IN_ERROR).assertDoesNotExist()
        rule.onNodeWithTag(SetupTags.CONTINUE).assertIsNotEnabled()

        // Re-check asks immediately with an empty code.
        rule.onNodeWithTag(SetupTags.SIGN_IN_RECHECK).performScrollTo().performClick()
        rule.waitUntil(TIMEOUT) { engine.codeCalls.isNotEmpty() }
        assertEquals("", engine.codeCalls.single())

        // The next Re-check finds the confirmation.
        engine.onCode = { LoginState("done", EMAIL, null, null, null) }
        rule.onNodeWithTag(SetupTags.SIGN_IN_RECHECK).performScrollTo().performClick()
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signedIn }
        rule.waitForIdle()
        rule.onNodeWithTag(SetupTags.SIGN_IN_ACCOUNT).assertExists()
        rule.onNodeWithTag(SetupTags.CONTINUE).assertIsEnabled()
    }

    @Test
    fun captchaStepShowsTheImageAndRetriesWithANewRound() {
        engine.onPassword = {
            LoginState(
                step = "captcha",
                email = EMAIL,
                verificationMethod = null,
                verificationReason = null,
                error = null,
                captchaImage = CAPTCHA_IMAGE,
            )
        }
        engine.onCaptcha = { answer ->
            if (answer == "abc123") {
                LoginState("done", EMAIL, null, null, null)
            } else {
                LoginState(
                    step = "captcha",
                    email = EMAIL,
                    verificationMethod = null,
                    verificationReason = null,
                    error = "that captcha answer was not accepted; try again",
                    captchaImage = CAPTCHA_IMAGE,
                )
            }
        }
        val viewModel = show()
        walkToSignIn(viewModel)

        rule.onNodeWithTag(SetupTags.SIGN_IN_EMAIL).performTextInput(EMAIL)
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_EMAIL_SUBMIT)
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signIn.phase == SignInPhase.PASSWORD }
        rule.onNodeWithTag(SetupTags.SIGN_IN_PASSWORD).performTextInput(SECRET)
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_PASSWORD_SUBMIT)
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signIn.phase == SignInPhase.CAPTCHA }

        // The inline image is shown; an empty answer cannot be submitted.
        rule.onNodeWithTag(SetupTags.SIGN_IN_CAPTCHA_IMAGE).assertIsDisplayed()
        rule.onNodeWithTag(SetupTags.SIGN_IN_CAPTCHA_SUBMIT).assertIsNotEnabled()
        rule.onNodeWithTag(SetupTags.SIGN_IN_CAPTCHA_BROWSER).assertIsDisplayed()

        // A wrong answer is a new round, not a dead end.
        rule.onNodeWithTag(SetupTags.SIGN_IN_CAPTCHA).performTextInput("wrong")
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_CAPTCHA_SUBMIT)
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signIn.error != null }
        rule.waitForIdle()
        assertEquals("wrong", engine.captchaCalls.single())
        rule.onNodeWithTag(SetupTags.SIGN_IN_CAPTCHA_IMAGE).assertIsDisplayed()
        rule.onNodeWithTag(SetupTags.SIGN_IN_CAPTCHA).assertExists()

        // The right answer completes the sign-in.
        rule.onNodeWithTag(SetupTags.SIGN_IN_CAPTCHA).performTextInput("abc123")
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_CAPTCHA_SUBMIT)
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signedIn }
        assertEquals(listOf("wrong", "abc123"), engine.captchaCalls)
    }

    @Test
    fun captchaBrowserFallbackSwitchesTheSameAttemptToTheBrowser() {
        engine.onPassword = {
            LoginState(
                step = "captcha",
                email = EMAIL,
                verificationMethod = null,
                verificationReason = null,
                error = null,
                captchaImage = CAPTCHA_IMAGE,
            )
        }
        engine.onCaptcha = { answer ->
            assertEquals("", answer)
            LoginState(
                step = "browser",
                email = EMAIL,
                verificationMethod = null,
                verificationReason = null,
                error = null,
                method = "browser",
                url = "https://accounts.firefox.com/signin",
                loginId = "captcha-fallback-1",
            )
        }
        val viewModel = show()
        walkToSignIn(viewModel)

        rule.onNodeWithTag(SetupTags.SIGN_IN_EMAIL).performTextInput(EMAIL)
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_EMAIL_SUBMIT)
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signIn.phase == SignInPhase.PASSWORD }
        rule.onNodeWithTag(SetupTags.SIGN_IN_PASSWORD).performTextInput(SECRET)
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_PASSWORD_SUBMIT)
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signIn.phase == SignInPhase.CAPTCHA }

        rule.onNodeWithTag(SetupTags.SIGN_IN_CAPTCHA_BROWSER).performScrollTo().performClick()
        rule.waitUntil(TIMEOUT) { viewModel.state.value.browser?.id == "captcha-fallback-1" }
        assertEquals(listOf(""), engine.captchaCalls)
        rule.onNodeWithTag(SetupTags.SIGN_IN_BROWSER_WAITING).assertExists()
    }

    @Test
    fun connectNowIsOfferedOnlyWithVpnConsentAndFinishesInOrder() {
        engine.onPassword = { LoginState("done", EMAIL, null, null, null) }
        permissions.vpn = true
        val viewModel = show()
        walkToSignIn(viewModel)
        signInWithPassword(viewModel)

        rule.onNodeWithTag(SetupTags.CONTINUE).performClick()
        rule.waitUntil(TIMEOUT) { viewModel.state.value.step == SetupStep.PERMISSIONS }
        rule.onNodeWithTag(SetupTags.CONTINUE).performClick()
        rule.waitUntil(TIMEOUT) { viewModel.state.value.step == SetupStep.ALWAYS_ON }

        rule.onNodeWithTag(SetupTags.CONNECT_NOW).assertExists()
        rule.onNodeWithTag(SetupTags.CONNECT_NOW).performClick()
        rule.waitUntil(TIMEOUT) { connected == 1 }
        assertEquals("the preference is written before the connect", 1, persisted)
    }

    // ---- helpers ----------------------------------------------------------

    private fun walkToSignIn(viewModel: SetupViewModel) {
        rule.onNodeWithTag(SetupTags.CONSENT_ACCEPT).performClick()
        rule.waitUntil(TIMEOUT) { viewModel.state.value.canContinue }
        rule.onNodeWithTag(SetupTags.CONTINUE).performClick()
        rule.waitUntil(TIMEOUT) { viewModel.state.value.step == SetupStep.SIGN_IN }
    }

    /**
     * The emulator IME can still cover a submit button after text entry; hide
     * it first so the scroll and tap land on the app's button, not the
     * keyboard window.
     */
    private fun submitWithKeyboardDismissed(tag: String) {
        rule.waitForIdle()
        Espresso.closeSoftKeyboard()
        rule.waitForIdle()
        rule.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private fun signInWithPassword(viewModel: SetupViewModel) {
        rule.onNodeWithTag(SetupTags.SIGN_IN_EMAIL).performTextInput(EMAIL)
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_EMAIL_SUBMIT)
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signIn.phase == SignInPhase.PASSWORD }
        rule.onNodeWithTag(SetupTags.SIGN_IN_PASSWORD).performTextReplacement("hunter2")
        submitWithKeyboardDismissed(SetupTags.SIGN_IN_PASSWORD_SUBMIT)
        rule.waitUntil(TIMEOUT) { viewModel.state.value.signedIn }
        rule.waitForIdle()
    }

    private fun passwordText(): String =
        rule.onNodeWithTag(SetupTags.SIGN_IN_PASSWORD)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.EditableText)
            ?.text
            .orEmpty()

    private fun palette(theme: ThemeId): KumihoColors =
        PaletteMapping.fromJson(
            dev.benyamin.kumiho.go.mobile.Mobile.palette(theme.id, KumihoAccent.BLUE.id),
            theme,
            KumihoAccent.BLUE,
        )

    private fun pendingLink(): LoginState = LoginState(
        step = "2fa",
        email = EMAIL,
        verificationMethod = null,
        verificationReason = null,
        error = "email link not confirmed yet; click the link in the email, then press Enter",
    )

    private companion object {
        const val EMAIL = "user@example.com"
        const val SECRET = "correct-horse-battery-staple"
        const val TIMEOUT = 10_000L
        const val CAPTCHA_IMAGE =
            "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAMAAAADCAIAAADZSiLoAAAAEElEQVR4nGP4z8AAQQxYWACPjgj4kWPEuQAAAABJRU5ErkJggg=="
    }
}

/** A scripted engine: every call is recorded, every reply is settable. */
internal class FakeSetupEngine : SetupEngine {
    val emailCalls = mutableListOf<String>()
    val passwordCalls = mutableListOf<String>()
    val codeCalls = mutableListOf<String>()
    val captchaCalls = mutableListOf<String>()
    val languageCalls = mutableListOf<String>()

    var onEmail: (String) -> LoginState = { LoginState("password", it, null, null, null) }
    var onPassword: (String) -> LoginState = { LoginState("done", "user@example.com", null, null, null) }
    var onCode: (String) -> LoginState = { pending() }
    var onCaptcha: (String) -> LoginState = { error("captcha is not used in this test") }
    var loginStartResult: suspend (String, String?) -> LoginState = { _, _ ->
        error("browser sign-in is not used in this test")
    }

    override suspend fun loginEmail(email: String): LoginState {
        emailCalls += email
        return onEmail(email)
    }

    override suspend fun loginPassword(password: String): LoginState {
        passwordCalls += password
        return onPassword(password)
    }

    override suspend fun login2fa(code: String, resend: Boolean): LoginState {
        codeCalls += code
        return onCode(code)
    }

    override suspend fun loginCaptcha(answer: String): LoginState {
        captchaCalls += answer
        return onCaptcha(answer)
    }

    override suspend fun refreshStatus(): EngineStatus = signedOutStatus()

    override suspend fun loginStart(method: String, email: String?): LoginState =
        loginStartResult(method, email)

    override suspend fun loginStatus(id: String): LoginState =
        error("no browser flow")

    override suspend fun loginComplete(redirectUrl: String, id: String?) = Unit

    override suspend fun loginCancel(id: String) = Unit

    override suspend fun accountsList(): Accounts =
        Accounts(emptyList(), null, false, 10, null, null, null)

    override suspend fun regionCheck(): RegionCheck =
        RegionCheck(emptyList(), emptyList(), browserBlocked = false, relayConfigured = false)

    override suspend fun setLanguage(value: String) {
        languageCalls += value
    }

    private fun pending(): LoginState = LoginState(
        step = "2fa",
        email = "user@example.com",
        verificationMethod = "email",
        verificationReason = null,
        error = "email link not confirmed yet; click the link in the email, then press Enter",
    )
}

/** Honest permission facts, driven by the test. */
internal class FakeSetupPermissions : SetupPermissions {
    var vpn = false
    var notifications = false
    var notificationsRuntimeRequired = false
    var alwaysOn = false
    var lockdown = false
    var policyRefreshes = 0

    override fun vpnConsentGranted(): Boolean = vpn
    override fun notificationsGranted(): Boolean = notifications
    override fun notificationsRuntimePermissionRequired(): Boolean = notificationsRuntimeRequired
    override fun alwaysOn(): Boolean = alwaysOn
    override fun lockdown(): Boolean = lockdown
    override fun refreshOsPolicy() {
        policyRefreshes++
    }
}

/** A signed-out engine status for the status read that opens sign-in. */
internal fun signedOutStatus(
    authenticated: Boolean = false,
    email: String? = null,
): EngineStatus = EngineStatus(
    state = if (authenticated) "IDLE" else "UNAUTHENTICATED",
    authenticated = authenticated,
    email = email,
    since = 0,
    tokenExpires = 0,
    passExpires = 0,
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
)
