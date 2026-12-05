package dev.benyamin.kumiho.ui.setup

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.components.KumihoErrorState
import dev.benyamin.kumiho.ui.i18n.ltrTechnical
import dev.benyamin.kumiho.ui.theme.Dimens

/**
 * A focus ring for the Material 3 buttons in this pane when it is shown inside
 * the ten-foot TV shell. Material 3's buttons do not draw one, so a focused
 * submit button would otherwise be invisible on a television.
 */
@Composable
private fun Modifier.tvButtonFocusRing(active: Boolean): Modifier {
    if (!active) return this
    var focused by remember { mutableStateOf(false) }
    return this
        .onFocusChanged { focused = it.isFocused }
        .border(
            width = if (focused) 2.dp else 0.dp,
            color = MaterialTheme.colorScheme.onPrimary,
            shape = ButtonDefaults.shape,
        )
}

/**
 * The inline image CAPTCHA (`data:image/…;base64,…`). A raster image decodes
 * once per URL; an unsupported payload renders nothing and the answer field
 * plus the browser fallback remain, so the flow is never trapped.
 */
@Composable
internal fun CaptchaImage(
    dataUrl: String?,
    modifier: Modifier = Modifier,
) {
    val image = remember(dataUrl) { decodeCaptchaImage(dataUrl) } ?: return
    Image(
        bitmap = image.asImageBitmap(),
        contentDescription = stringResource(R.string.sign_in_captcha_image),
        contentScale = ContentScale.Fit,
        modifier = modifier
            .heightIn(max = 120.dp)
            .testTag(SetupTags.SIGN_IN_CAPTCHA_IMAGE),
    )
}

private fun decodeCaptchaImage(dataUrl: String?): Bitmap? {
    if (dataUrl == null || !dataUrl.startsWith("data:image/")) return null
    val comma = dataUrl.indexOf(',')
    if (comma <= 0 || !dataUrl.substring(0, comma).endsWith(";base64")) return null
    return runCatching {
        val bytes = Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

/** The wire value Firefox Accounts uses for the emailed numeric code. */
private const val EMAIL_2FA_METHOD = "email-2fa"

/**
 * The Firefox Accounts pane: email, password, then either a code, an image
 * CAPTCHA, or the email-link waiting state. It is UI only — no view model, no
 * engine, no Android permission API — so the Account screen (T15) can reuse it.
 *
 * Secrets never leave the composable: the password, the code and the CAPTCHA
 * answer live in `remember` (never `rememberSaveable`, so they are not written
 * to the saved instance state) and are cleared synchronously the moment their
 * submit is pressed, before the caller sees them.
 */
@Composable
fun SignInPane(
    state: SignInPaneState,
    onSubmitEmail: (String) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onSubmitCode: (String) -> Unit,
    onRecheck: () -> Unit,
    onSubmitCaptcha: (String) -> Unit,
    onBrowser: (() -> Unit)? = null,
    onCaptchaBrowser: (() -> Unit)? = null,
    onResendCode: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    signedInNote: String? = null,
    tvFocus: Boolean = false,
) {
    var email by rememberSaveable { mutableStateOf(state.email) }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var captcha by remember { mutableStateOf("") }

    val focusManager = LocalFocusManager.current
    val emailFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val codeFocus = remember { FocusRequester() }
    val captchaFocus = remember { FocusRequester() }

    LaunchedEffect(state.phase, tvFocus) {
        if (!tvFocus) return@LaunchedEffect
        val target = when (state.phase) {
            SignInPhase.PASSWORD -> passwordFocus
            SignInPhase.CODE -> codeFocus
            SignInPhase.CAPTCHA -> captchaFocus
            else -> null
        }
        target?.let { runCatching { it.requestFocus() } }
    }

    val downToNext = Modifier.onPreviewKeyEvent { event ->
        if (tvFocus && event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
            focusManager.moveFocus(FocusDirection.Down)
            true
        } else {
            false
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space4),
    ) {
        when (state.phase) {
            SignInPhase.EMAIL -> {
                if (onBrowser != null) {
                    Button(
                        shape = MaterialTheme.shapes.small,
                        onClick = onBrowser,
                        enabled = !state.busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.ControlHeight)
                            .tvButtonFocusRing(tvFocus)
                            .testTag(SetupTags.SIGN_IN_BROWSER),
                    ) {
                        Text(stringResource(R.string.sign_in_browser))
                    }
                    Text(
                        text = stringResource(R.string.sign_in_browser_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = stringResource(R.string.sign_in_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.sign_in_email_label)) },
                    singleLine = true,
                    enabled = !state.busy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSubmitEmail(email) }),
                    textStyle = MaterialTheme.typography.bodyLarge.ltrTechnical(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(emailFocus)
                        .then(downToNext)
                        .testTag(SetupTags.SIGN_IN_EMAIL),
                )
                if (onBrowser != null) {
                    OutlinedButton(
                        shape = MaterialTheme.shapes.small,
                        onClick = { onSubmitEmail(email) },
                        enabled = !state.busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.ControlHeight)
                            .tvButtonFocusRing(tvFocus)
                            .testTag(SetupTags.SIGN_IN_EMAIL_SUBMIT),
                    ) {
                        Text(stringResource(R.string.sign_in_email_submit))
                    }
                } else {
                    Button(
                        shape = MaterialTheme.shapes.small,
                        onClick = { onSubmitEmail(email) },
                        enabled = !state.busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.ControlHeight)
                            .tvButtonFocusRing(tvFocus)
                            .testTag(SetupTags.SIGN_IN_EMAIL_SUBMIT),
                    ) {
                        Text(stringResource(R.string.sign_in_email_submit))
                    }
                }
            }

            SignInPhase.PASSWORD -> {
                Text(
                    text = stringResource(R.string.sign_in_password_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (state.email.isNotBlank()) {
                    Text(
                        text = state.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.sign_in_password_label)) },
                    singleLine = true,
                    enabled = !state.busy,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            val value = password
                            password = ""
                            onSubmitPassword(value)
                        },
                    ),
                    textStyle = MaterialTheme.typography.bodyLarge.ltrTechnical(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(passwordFocus)
                        .then(downToNext)
                        .testTag(SetupTags.SIGN_IN_PASSWORD),
                )
                Text(
                    text = stringResource(R.string.sign_in_password_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    shape = MaterialTheme.shapes.small,
                    onClick = {
                        val value = password
                        password = ""
                        onSubmitPassword(value)
                    },
                    enabled = !state.busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.ControlHeight)
                        .tvButtonFocusRing(tvFocus)
                        .testTag(SetupTags.SIGN_IN_PASSWORD_SUBMIT),
                ) {
                    Text(stringResource(R.string.sign_in_password_submit))
                }
            }

            SignInPhase.CODE -> {
                Text(
                    text = stringResource(R.string.sign_in_code_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (state.email.isNotBlank()) {
                    Text(
                        text = state.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val reason = state.verificationReason
                if (!reason.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.sign_in_reason, reason),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = stringResource(R.string.sign_in_code_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.codeSent) {
                    Text(
                        text = stringResource(R.string.sign_in_code_sent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag(SetupTags.SIGN_IN_CODE_SENT),
                    )
                }
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text(stringResource(R.string.sign_in_code_label)) },
                    singleLine = true,
                    enabled = !state.busy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            val value = code
                            code = ""
                            onSubmitCode(value)
                        },
                    ),
                    textStyle = MaterialTheme.typography.bodyLarge.ltrTechnical(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(codeFocus)
                        .then(downToNext)
                        .testTag(SetupTags.SIGN_IN_CODE),
                )
                Button(
                    shape = MaterialTheme.shapes.small,
                    onClick = {
                        val value = code
                        code = ""
                        onSubmitCode(value)
                    },
                    enabled = !state.busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.ControlHeight)
                        .tvButtonFocusRing(tvFocus)
                        .testTag(SetupTags.SIGN_IN_CODE_SUBMIT),
                ) {
                    Text(stringResource(R.string.sign_in_code_submit))
                }
                if (onResendCode != null && state.verificationMethod == EMAIL_2FA_METHOD) {
                    TextButton(
                        onClick = onResendCode,
                        enabled = !state.busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.ControlHeight)
                            .tvButtonFocusRing(tvFocus)
                            .testTag(SetupTags.SIGN_IN_CODE_RESEND),
                    ) {
                        Text(stringResource(R.string.sign_in_code_resend))
                    }
                }
            }

            SignInPhase.CAPTCHA -> {
                Text(
                    text = stringResource(R.string.sign_in_captcha_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (state.email.isNotBlank()) {
                    Text(
                        text = state.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                CaptchaImage(
                    dataUrl = state.captchaImage,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.sign_in_captcha_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = captcha,
                    onValueChange = { captcha = it },
                    label = { Text(stringResource(R.string.sign_in_captcha_label)) },
                    singleLine = true,
                    enabled = !state.busy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            val value = captcha
                            captcha = ""
                            if (value.isNotBlank()) onSubmitCaptcha(value)
                        },
                    ),
                    textStyle = MaterialTheme.typography.bodyLarge.ltrTechnical(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(captchaFocus)
                        .then(downToNext)
                        .testTag(SetupTags.SIGN_IN_CAPTCHA),
                )
                Button(
                    shape = MaterialTheme.shapes.small,
                    onClick = {
                        val value = captcha
                        captcha = ""
                        onSubmitCaptcha(value)
                    },
                    enabled = !state.busy && captcha.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.ControlHeight)
                        .tvButtonFocusRing(tvFocus)
                        .testTag(SetupTags.SIGN_IN_CAPTCHA_SUBMIT),
                ) {
                    Text(stringResource(R.string.sign_in_captcha_submit))
                }
                if (onCaptchaBrowser != null) {
                    TextButton(
                        onClick = onCaptchaBrowser,
                        enabled = !state.busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvButtonFocusRing(tvFocus)
                            .testTag(SetupTags.SIGN_IN_CAPTCHA_BROWSER),
                    ) {
                        Text(stringResource(R.string.sign_in_captcha_browser))
                    }
                }
            }

            SignInPhase.EMAIL_LINK_WAITING -> {
                Text(
                    text = stringResource(R.string.sign_in_link_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.sign_in_link_text,
                        state.email.ifBlank { state.accountEmail.orEmpty() },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(SetupTags.SIGN_IN_WAITING),
                    verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.sign_in_link_waiting),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(R.string.sign_in_link_polling),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    shape = MaterialTheme.shapes.small,
                    onClick = onRecheck,
                    enabled = !state.busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.ControlHeight)
                        .tvButtonFocusRing(tvFocus)
                        .testTag(SetupTags.SIGN_IN_RECHECK),
                ) {
                    Text(stringResource(R.string.sign_in_recheck))
                }
            }

            SignInPhase.AUTHENTICATED -> {
                Text(
                    text = stringResource(R.string.sign_in_signed_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.sign_in_signed_as,
                        state.accountEmail?.takeIf { it.isNotBlank() } ?: state.email,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag(SetupTags.SIGN_IN_ACCOUNT),
                )
                Text(
                    text = signedInNote ?: stringResource(R.string.sign_in_signed_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        val errorText = state.error ?: state.message?.let { setupMessageText(it) }
        if (!errorText.isNullOrBlank()) {
            KumihoErrorState(
                message = errorText,
                title = stringResource(R.string.sign_in_error_title),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.Space1)
                    .testTag(SetupTags.SIGN_IN_ERROR),
            )
        }
    }
}

/** The copy for a locally generated message, resolved from `strings.xml`. */
@Composable
internal fun setupMessageText(message: SetupMessage): String = stringResource(
    when (message) {
        SetupMessage.EMAIL_REQUIRED -> R.string.sign_in_email_required
        SetupMessage.PASSWORD_REQUIRED -> R.string.sign_in_password_required
        SetupMessage.CODE_REQUIRED -> R.string.sign_in_code_required
        SetupMessage.CAPTCHA_REQUIRED -> R.string.sign_in_captcha_required
        SetupMessage.UNEXPECTED_STEP -> R.string.sign_in_unexpected_step
        SetupMessage.NO_BROWSER -> R.string.sign_in_no_browser
        SetupMessage.BROWSER_START_FAILED -> R.string.sign_in_browser_start_failed
    },
)
