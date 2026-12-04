package dev.benyamin.kumiho.ui.guide

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.data.AppLanguage
import dev.benyamin.kumiho.engine.EngineClient
import dev.benyamin.kumiho.engine.EngineStatus
import dev.benyamin.kumiho.engine.RegionCheck
import dev.benyamin.kumiho.engine.RegionHost
import dev.benyamin.kumiho.engine.RelayTest
import dev.benyamin.kumiho.engine.Settings
import dev.benyamin.kumiho.ui.components.CardLevel
import dev.benyamin.kumiho.ui.i18n.PersianFormat
import dev.benyamin.kumiho.ui.i18n.ltrTechnical
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The overlay's data, split from the overlay so Compose tests need no engine. */
data class BlockedRegionGuideState(
    val check: RegionCheck? = null,
    val checkError: String? = null,
    val checking: Boolean = true,
    val status: EngineStatus? = null,
    val settings: Settings? = null,
    val busy: Boolean = false,
    val notice: String? = null,
    val relayUrl: String = "",
    val relayToken: String = "",
    val relayBusy: Boolean = false,
    val relayResult: RelayTest? = null,
    val remainingSeconds: Long = 0,
)

/** Every user action the guide can run; the route owns the engine calls. */
data class BlockedRegionGuideActions(
    val onClose: () -> Unit,
    val onRecheck: () -> Unit,
    val onPrepare: () -> Unit,
    val onConnect: () -> Unit,
    val onRelayUrlChange: (String) -> Unit,
    val onSaveRelayUrl: () -> Unit,
    val onRelayTokenChange: (String) -> Unit,
    val onSaveRelayToken: () -> Unit,
    val onTestRelay: () -> Unit,
)

/**
 * The reusable Blocked region guide (v0.11.0), shared by phone and TV. It is
 * not a wizard step: setup opens it after the consent preflight, Settings →
 * Region opens it, and the dashboard's region error notice opens it.
 *
 * Prepare is the hero: when the pass is ready, the same card shows the
 * countdown, Connect and Dashboard. Network check, the two fallbacks and the
 * account-bound pass note follow.
 */
@Composable
fun BlockedRegionGuide(
    container: AppContainer,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val engine by container.vpnServiceCoordinator.engine.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val requiresSignIn = stringResource(R.string.guide_requires_sign_in)
    val disconnectFirst = stringResource(R.string.guide_disconnect_first)
    val prepareDone = stringResource(R.string.guide_prepare_done)

    var check by remember { mutableStateOf<RegionCheck?>(null) }
    var checkError by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf<EngineStatus?>(null) }
    var settings by remember { mutableStateOf<Settings?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var relayUrl by remember { mutableStateOf("") }
    var relayToken by remember { mutableStateOf("") }
    var relayBusy by remember { mutableStateOf(false) }
    var relayResult by remember { mutableStateOf<RelayTest?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    suspend fun reload(engine: EngineClient) {
        checking = true
        checkError = null
        runCatching { engine.regionCheck() }
            .onSuccess { check = it }
            .onFailure { checkError = it.message ?: it.javaClass.simpleName }
        checking = false
        runCatching { engine.refreshStatus() }.onSuccess { status = it }
        runCatching { engine.settings() }.onSuccess {
            settings = it
            if (relayUrl.isBlank()) relayUrl = it.relayUrl ?: ""
        }
    }

    LaunchedEffect(engine) {
        engine?.let { reload(it) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            nowMillis = System.currentTimeMillis()
        }
    }

    BackHandler(enabled = true) { onClose() }

    val passExpires = status?.passExpires?.takeIf { it > 0 } ?: 0L
    val remaining = passExpires - nowMillis / 1_000
    val authenticated = status?.authenticated == true
    val idle = status?.state == "IDLE"

    fun prepare() {
        val client = engine ?: return
        if (!authenticated) {
            notice = requiresSignIn
            return
        }
        if (!idle) {
            notice = disconnectFirst
            return
        }
        busy = true
        notice = null
        scope.launch {
            runCatching { client.prepare(); client.refreshStatus() }
                .onSuccess {
                    status = it
                    notice = prepareDone
                }
                .onFailure {
                    notice = it.message ?: it.javaClass.simpleName
                }
            busy = false
        }
    }

    fun connect() {
        val client = engine ?: return
        busy = true
        notice = null
        scope.launch {
            runCatching { client.connect() }
                .onSuccess { onClose() }
                .onFailure { notice = it.message ?: it.javaClass.simpleName }
            busy = false
        }
    }

    fun saveRelayUrl() {
        val client = engine ?: return
        relayBusy = true
        scope.launch {
            runCatching { client.setSetting("relay_url", relayUrl.trim()) }
                .onFailure { notice = it.message ?: it.javaClass.simpleName }
            relayBusy = false
        }
    }

    fun saveRelayToken() {
        val client = engine ?: return
        if (relayToken.isBlank()) return
        relayBusy = true
        scope.launch {
            runCatching { client.setSetting("relay_token", relayToken) }
                .onSuccess {
                    relayToken = ""
                    settings = client.settings()
                }
                .onFailure { notice = it.message ?: it.javaClass.simpleName }
            relayBusy = false
        }
    }

    fun testRelay() {
        val client = engine ?: return
        relayBusy = true
        relayResult = null
        scope.launch {
            runCatching { client.relayTest() }
                .onSuccess { relayResult = it }
                .onFailure { notice = it.message ?: it.javaClass.simpleName }
            relayBusy = false
        }
    }

    BlockedRegionGuideContent(
        state = BlockedRegionGuideState(
            check = check,
            checkError = checkError,
            checking = checking,
            status = status,
            settings = settings,
            busy = busy,
            notice = notice,
            relayUrl = relayUrl,
            relayToken = relayToken,
            relayBusy = relayBusy,
            relayResult = relayResult,
            remainingSeconds = remaining,
        ),
        actions = BlockedRegionGuideActions(
            onClose = onClose,
            onRecheck = { engine?.let { client -> scope.launch { reload(client) } } },
            onPrepare = ::prepare,
            onConnect = ::connect,
            onRelayUrlChange = { relayUrl = it },
            onSaveRelayUrl = ::saveRelayUrl,
            onRelayTokenChange = { relayToken = it },
            onSaveRelayToken = ::saveRelayToken,
            onTestRelay = ::testRelay,
        ),
        modifier = modifier,
    )
}

/** The stateless guide content: hero, network, fallbacks, footer. */
@Composable
fun BlockedRegionGuideContent(
    state: BlockedRegionGuideState,
    actions: BlockedRegionGuideActions,
    modifier: Modifier = Modifier,
) {
    val authenticated = state.status?.authenticated == true
    val check = state.check
    val passExpires = state.status?.passExpires?.takeIf { it > 0 } ?: 0L
    val hasPass = state.remainingSeconds > 0
    val language = LocalAppLanguage.current
    var optionTwoOpen by rememberSaveable { mutableStateOf(true) }
    var optionThreeOpen by rememberSaveable { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("guide_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime))
                .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space3),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space3),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.guide_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = actions.onClose,
                    modifier = Modifier
                        .heightIn(min = Dimens.TouchTarget)
                        .testTag("guide_close"),
                ) {
                    Text(stringResource(R.string.guide_close))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.Space3),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = Dimens.ContentMaxWidth)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.Space3),
                ) {
                    GuideCard(level = CardLevel.Accent, tag = "guide_hero") {
                        Text(
                            text = stringResource(R.string.guide_hero_eyebrow),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = when {
                                !authenticated -> stringResource(R.string.guide_hero_sign_in_title)
                                hasPass -> stringResource(R.string.guide_hero_ready_title)
                                passExpires > 0 -> stringResource(R.string.guide_hero_expired_title)
                                else -> stringResource(R.string.guide_hero_no_pass_title)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!authenticated) {
                            Text(
                                text = stringResource(R.string.guide_requires_sign_in),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else if (hasPass) {
                            Column(
                                modifier = Modifier.testTag("guide_pass"),
                                verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.guide_pass_ready,
                                        shortClock(state.remainingSeconds, language),
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("guide_pass_countdown"),
                                )
                            }
                        } else if (passExpires > 0) {
                            Text(
                                text = stringResource(R.string.guide_pass_expired),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        } else {
                            listOf(
                                R.string.guide_option_one_step1,
                                R.string.guide_option_one_step2,
                                R.string.guide_option_one_step3,
                            ).forEachIndexed { index, res ->
                                Text(
                                    text = "${index + 1}. ${stringResource(res)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = stringResource(R.string.guide_option_one_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (hasPass) {
                                    FilledTonalButton(
                                        shape = MaterialTheme.shapes.small,
                                        onClick = actions.onConnect,
                                        enabled = !state.busy,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = Dimens.ControlHeight)
                                            .testTag("guide_connect"),
                                    ) {
                                        Text(stringResource(R.string.guide_connect))
                                    }
                                    OutlinedButton(
                                        shape = MaterialTheme.shapes.small,
                                        onClick = actions.onPrepare,
                                        enabled = !state.busy,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = Dimens.ControlHeight)
                                            .testTag("guide_prepare"),
                                    ) {
                                        Text(stringResource(R.string.guide_prepare_again))
                                    }
                                } else {
                                    FilledTonalButton(
                                        shape = MaterialTheme.shapes.small,
                                        onClick = actions.onPrepare,
                                        enabled = authenticated && !state.busy,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = Dimens.ControlHeight)
                                            .testTag("guide_prepare"),
                                    ) {
                                        Text(
                                            if (state.busy) {
                                                stringResource(R.string.guide_preparing)
                                            } else {
                                                stringResource(R.string.guide_prepare)
                                            },
                                        )
                                    }
                                }
                            }
                            // A navigation link, not a third action: on a phone
                            // a three-button row squeezes Prepare again onto two
                            // lines, so the link sits on its own quiet line.
                            TextButton(
                                onClick = actions.onClose,
                                modifier = Modifier
                                    .heightIn(min = Dimens.TouchTarget)
                                    .testTag("guide_dashboard"),
                            ) {
                                Text(stringResource(R.string.guide_dashboard))
                            }
                        }
                    }

                    GuideCard(level = CardLevel.Base, tag = "guide_network") {
                        Text(
                            text = stringResource(R.string.guide_network_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        when {
                            state.checking -> Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.padding(4.dp))
                                Text(
                                    text = stringResource(R.string.guide_checking),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            state.checkError != null -> Text(
                                text = stringResource(R.string.guide_check_error, state.checkError),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            check != null -> {
                                val blocked = check.blocked.orEmpty()
                                Text(
                                    text = if (blocked.isEmpty()) {
                                        stringResource(R.string.guide_check_clear)
                                    } else {
                                        stringResource(R.string.guide_check_blocked, blocked.size)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                check.hosts.orEmpty().forEach { host ->
                                    HostRow(host)
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.guide_browser_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("guide_browser_caveat"),
                        )
                        OutlinedButton(
                            shape = MaterialTheme.shapes.small,
                            onClick = actions.onRecheck,
                            enabled = !state.checking,
                            modifier = Modifier
                                .heightIn(min = Dimens.TouchTarget)
                                .testTag("guide_recheck"),
                        ) {
                            Text(stringResource(R.string.guide_recheck))
                        }
                    }

                    GuideCard(level = CardLevel.Base, tag = "guide_option_two") {
                        CollapsibleHeader(
                            title = stringResource(R.string.guide_option_two),
                            expanded = optionTwoOpen,
                            onClick = { optionTwoOpen = !optionTwoOpen },
                            tag = "guide_option_two_toggle",
                        )
                        if (optionTwoOpen) {
                            listOf(
                                R.string.guide_option_two_step1,
                                R.string.guide_option_two_step2,
                                R.string.guide_option_two_step3,
                                R.string.guide_option_two_step4,
                                R.string.guide_option_two_step5,
                            ).forEachIndexed { index, res ->
                                Text(
                                    text = "${index + 1}. ${stringResource(res)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = stringResource(R.string.guide_option_two_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    GuideCard(level = CardLevel.Base, tag = "guide_option_three") {
                        CollapsibleHeader(
                            title = stringResource(R.string.guide_option_three),
                            expanded = optionThreeOpen,
                            onClick = { optionThreeOpen = !optionThreeOpen },
                            tag = "guide_option_three_toggle",
                        )
                        if (optionThreeOpen) {
                            Text(
                                text = stringResource(R.string.guide_option_three_intro),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = state.relayUrl,
                                onValueChange = actions.onRelayUrlChange,
                                label = { Text(stringResource(R.string.guide_relay_url)) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.ltrTechnical(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                shape = MaterialTheme.shapes.small,
                                onClick = actions.onSaveRelayUrl,
                                enabled = !state.relayBusy,
                                modifier = Modifier.heightIn(min = Dimens.TouchTarget),
                            ) {
                                Text(stringResource(R.string.guide_relay_save_url))
                            }
                            OutlinedTextField(
                                value = state.relayToken,
                                onValueChange = actions.onRelayTokenChange,
                                label = { Text(stringResource(R.string.guide_relay_token)) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.ltrTechnical(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                shape = MaterialTheme.shapes.small,
                                onClick = actions.onSaveRelayToken,
                                enabled = !state.relayBusy,
                                modifier = Modifier.heightIn(min = Dimens.TouchTarget),
                            ) {
                                Text(stringResource(R.string.guide_relay_save_token))
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
                            ) {
                                OutlinedButton(
                                    shape = MaterialTheme.shapes.small,
                                    onClick = actions.onTestRelay,
                                    enabled = !state.relayBusy,
                                    modifier = Modifier.heightIn(min = Dimens.TouchTarget),
                                ) {
                                    Text(stringResource(R.string.guide_relay_test))
                                }
                                Text(
                                    text = relayResultText(state.relayResult, state.relayBusy),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        state.relayResult?.ok == true -> MaterialTheme.colorScheme.primary
                                        state.relayResult != null -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            if (state.settings?.relayTokenSet == true) {
                                Text(
                                    text = stringResource(R.string.settings_relay_token_set),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = stringResource(R.string.guide_relay_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.guide_pass_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("guide_footer"),
                    )
                    if (!authenticated) {
                        Text(
                            text = stringResource(R.string.guide_close_to_sign_in),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    state.notice?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsibleHeader(
    title: String,
    expanded: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.TouchTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = if (expanded) {
                Icons.Filled.KeyboardArrowDown
            } else {
                Icons.AutoMirrored.Filled.KeyboardArrowRight
            },
            contentDescription = stringResource(
                if (expanded) R.string.settings_collapse else R.string.settings_expand,
            ),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GuideCard(
    level: CardLevel,
    tag: String,
    content: @Composable () -> Unit,
) {
    val house = LocalKumihoColors.current
    val color = when (level) {
        CardLevel.Base, CardLevel.Low -> MaterialTheme.colorScheme.surfaceContainerLow
        CardLevel.Accent -> house.primarySurface
    }
    val border = when (level) {
        CardLevel.Accent -> house.primaryLine
        CardLevel.Base, CardLevel.Low -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
        shape = MaterialTheme.shapes.medium,
        color = color,
        border = BorderStroke(1.dp, border),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.Space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            content()
        }
    }
}

@Composable
private fun HostRow(host: RegionHost) {
    val tone = when (host.status) {
        "blocked" -> MaterialTheme.colorScheme.error
        "unknown" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guide_host_${host.host}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        Text(
            text = host.host,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = when (host.status) {
                "blocked" -> stringResource(R.string.guide_status_blocked)
                "unknown" -> stringResource(R.string.guide_status_unknown)
                else -> stringResource(R.string.guide_status_reachable)
            },
            style = MaterialTheme.typography.labelMedium,
            color = tone,
        )
    }
}

@Composable
private fun relayResultText(result: RelayTest?, busy: Boolean): String = when {
    busy -> stringResource(R.string.guide_relay_testing)
    result == null -> ""
    result.ok && result.latencyMs != null ->
        stringResource(R.string.guide_relay_ok_latency, result.latencyMs)
    result.ok -> stringResource(R.string.guide_relay_ok)
    result.status == 401 || result.status == 403 -> stringResource(R.string.guide_relay_rejected)
    else -> stringResource(R.string.guide_relay_unreachable, result.error ?: "HTTP ${result.status}")
}

/** "m:ss" for the pass countdown; never negative. */
private fun shortClock(seconds: Long, language: AppLanguage): String {
    val safe = seconds.coerceAtLeast(0)
    return if (language == AppLanguage.PERSIAN) {
        val minutes = PersianFormat.formatNumber(safe / 60)
        val secondsPart = PersianFormat.formatNumber(safe % 60).padStart(2, '۰')
        "$minutes:$secondsPart"
    } else {
        "${safe / 60}:${(safe % 60).toString().padStart(2, '0')}"
    }
}
