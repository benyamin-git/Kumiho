package dev.benyamin.kumiho.ui.settings

import androidx.compose.ui.graphics.Color
import dev.benyamin.kumiho.data.AppLanguage
import dev.benyamin.kumiho.data.BypassError
import dev.benyamin.kumiho.engine.Settings
import dev.benyamin.kumiho.ui.theme.AppFont
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoColors
import dev.benyamin.kumiho.ui.theme.ThemeId
import dev.benyamin.kumiho.vpn.SplitMode

/** The tone of a screen-level notice; the icon carries the meaning too. */
enum class SettingsNoticeTone { WARNING, ERROR }

/** Copy the view model chooses itself; the screen resolves it to a resource. */
enum class SettingsMessage {
    REFRESH_FAILED,
    REFRESH_AFTER_SAVE_FAILED,
}

/** The one notice a settings load can produce, with its one retry. */
data class SettingsNotice(
    val message: SettingsMessage,
    val detail: String,
    val tone: SettingsNoticeTone,
    val retry: Boolean = true,
)

/**
 * Android's app-level battery state. `Unrestricted` is the green exemption;
 * `Optimized` is the normal amber state; `Restricted` is the red background
 * restriction; `Unknown` is used when the platform facts cannot be read.
 */
enum class BatteryOptimization { UNRESTRICTED, OPTIMIZED, RESTRICTED, UNKNOWN }

/** Pure mapping from the two Android facts, kept out of the Compose layer. */
fun batteryOptimizationState(
    ignoringOptimizations: Boolean?,
    backgroundRestricted: Boolean?,
): BatteryOptimization = when {
    ignoringOptimizations == null -> BatteryOptimization.UNKNOWN
    ignoringOptimizations -> BatteryOptimization.UNRESTRICTED
    backgroundRestricted == true -> BatteryOptimization.RESTRICTED
    else -> BatteryOptimization.OPTIMIZED
}

/**
 * One inline row error: either the engine's own words, or a client validation
 * the screen formats from resources. Meaning is never carried by colour alone.
 */
data class SettingsRowError(
    val key: String,
    val text: String? = null,
    val validation: SettingInput.Invalid? = null,
)

/** The Test relay action's inline result. */
sealed interface RelayTestState {
    data object Idle : RelayTestState

    data object Running : RelayTestState

    data class Ok(val latencyMs: Double?) : RelayTestState

    data object Rejected : RelayTestState

    data class Unreachable(val detail: String) : RelayTestState
}

/** The shared update state: launch prompt, manual check, download and install. */
sealed interface UpdateState {
    data object Idle : UpdateState

    data object Checking : UpdateState

    data object UpToDate : UpdateState

    data class Available(
        val version: String,
        val url: String,
        val installable: Boolean = false,
        val installError: UpdateFailure? = null,
    ) : UpdateState

    data class Downloading(val version: String, val progress: Int) : UpdateState

    data class ReadyToInstall(val version: String) : UpdateState

    data class Installing(val version: String) : UpdateState

    data class Installed(val version: String) : UpdateState

    data class Failed(val failure: UpdateFailure) : UpdateState
}

/**
 * The whole Settings screen state. The view model produces the engine
 * snapshot; the route overlays the app-scoped update state. The screen reads
 * it and never writes engine state itself.
 */
data class SettingsState(
    /** The first load is running and there is no snapshot yet. */
    val loading: Boolean = true,
    /** At least one load succeeded. */
    val loaded: Boolean = false,
    /** The last successful engine snapshot; kept through a failed change. */
    val snapshot: Settings? = null,
    /** The first load failed and there is no snapshot to show. */
    val loadError: String? = null,
    /** The open accordion groups; app and Android VPN open, the rest closed. */
    val expandedGroups: Set<SettingsGroup> = setOf(
        SettingsGroup.APP,
        SettingsGroup.ANDROID_VPN,
    ),
    /** The key whose change (set or reset) is in flight; all engine rows are locked. */
    val applyingKey: String? = null,
    /** The last inline row error; a new edit or reopen clears it. */
    val rowError: SettingsRowError? = null,
    /** A refresh failure that retained the snapshot, with a retry. */
    val notice: SettingsNotice? = null,
    /** Projected from the app-scoped update manager while Settings is open. */
    val update: UpdateState = UpdateState.Idle,
    val appVersion: String = "",
    val engineVersion: String = "",
    /** The last Test relay result; token values never enter this state. */
    val relayTest: RelayTestState = RelayTestState.Idle,
) {
    val hasSnapshot: Boolean get() = snapshot != null

    val showLoading: Boolean get() = loading && !hasSnapshot

    val showError: Boolean get() = loadError != null && !hasSnapshot

    /** One change at a time: every engine row is disabled while this is true. */
    val applying: Boolean get() = applyingKey != null

    fun isOverridden(key: String): Boolean {
        val spec = SettingsCatalog.byKey(key) ?: return false
        return snapshot?.overridden?.contains(key) == true &&
            !spec.readOnly &&
            spec.kind != SettingKind.ACTION
    }

    fun errorFor(key: String): SettingsRowError? = rowError?.takeIf { it.key == key }

    fun isGroupExpanded(group: SettingsGroup): Boolean = group in expandedGroups

    fun valueOf(key: String): String {
        val spec = SettingsCatalog.byKey(key) ?: return ""
        val current = snapshot ?: return ""
        return SettingsMapper.valueOf(spec, current)
    }
}

/**
 * The Android and appearance facts the screen needs. They are read by the
 * route (never by the view model) so the view model stays a plain JVM machine.
 */
data class SettingsAppState(
    val theme: ThemeId = ThemeId.LIGHT,
    val accent: KumihoAccent = KumihoAccent.Default,
    /** The App / System font choice; typography only. */
    val font: AppFont = AppFont.APP,
    /** Glass effects; on by default and applied before first paint. */
    val glassEnabled: Boolean = true,
    /** Solid miniatures for all three themes at the active accent. */
    val themePreviews: Map<ThemeId, KumihoColors> = emptyMap(),
    /** The accent triads for the active theme. */
    val accentPalettes: Map<KumihoAccent, KumihoColors> = emptyMap(),
    /** Accent swatches from the Go palette; empty means the names stand alone. */
    val accentPreviews: Map<KumihoAccent, Color> = emptyMap(),
    val alwaysOn: Boolean = false,
    val lockdown: Boolean = false,
    val notificationsAllowed: Boolean = false,
    /** The Android battery state, not an engine setting. */
    val battery: BatteryOptimization = BatteryOptimization.UNKNOWN,
    /** A failed system-settings launch, shown inline so it can never crash. */
    val launchError: String? = null,
    /** The saved split-tunnel mode; Off is the safe first-run default. */
    val splitMode: SplitMode = SplitMode.OFF,
    /** How many apps the saved split-tunnel selection contains. */
    val splitAppCount: Int = 0,
    /** The saved allow-bypass choice; Off until loaded. */
    val bypassEnabled: Boolean = false,
    /** The initial load finished, so the switch may be used. */
    val bypassLoaded: Boolean = false,
    /** A full tunnel is live and was built with a different value. */
    val bypassNeedsReconnect: Boolean = false,
    /** A fixed load/save error under the row, if any. */
    val bypassError: BypassError? = null,
    /** The saved language preference: `system`, `en` or `fa`. */
    val languagePreference: String = "system",
    /** The language currently rendered, used by the System note. */
    val effectiveLanguage: AppLanguage = AppLanguage.ENGLISH,
)

/**
 * Every callback the stateless Settings screen needs. [onOpenSplitTunneling] is
 * the deliberate T14 seam: T13 renders no split row and no dead click, and T14
 * wires the real screen here.
 */
data class SettingsActions(
    val onToggleAdvanced: () -> Unit,
    val onToggleGroup: (SettingsGroup) -> Unit = {},
    val onToggle: (key: String, checked: Boolean) -> Unit,
    val onApply: (key: String, raw: String) -> Unit,
    val onReset: (key: String) -> Unit,
    val onClearError: (key: String) -> Unit,
    val onRetryLoad: () -> Unit,
    val onRetryNotice: () -> Unit,
    val onDismissNotice: () -> Unit,
    val onThemeSelected: (ThemeId) -> Unit,
    val onAccentSelected: (KumihoAccent) -> Unit,
    /** Writes the App / System font choice immediately. */
    val onFontSelected: (AppFont) -> Unit = {},
    /** Turns the phone glass material on or off. */
    val onGlassChanged: (Boolean) -> Unit = {},
    val onCheckForUpdates: () -> Unit,
    val onOpenRelease: (url: String) -> Unit,
    val onOpenNotificationSettings: () -> Unit,
    val onOpenBatterySettings: () -> Unit,
    val onOpenVpnSettings: () -> Unit,
    val onDismissLaunchError: () -> Unit,
    val onToggleBypass: (Boolean) -> Unit,
    val onOpenSplitTunneling: (() -> Unit)? = null,
    val onTestRelay: () -> Unit = {},
    /** Writes the app language immediately and to the engine. */
    val onLanguageSelected: (String) -> Unit = {},
    /** Retries a failed language write with the current preference. */
    val onRetryLanguage: () -> Unit = {},
    /** Opens the app-scoped Blocked region guide (v0.11.0). */
    val onOpenGuide: () -> Unit = {},
    /** Downloads, verifies and opens the installer for an available update. */
    val onInstallUpdate: () -> Unit = {},
)

/** Stable test tags for the Compose tests; all live under `settings_`. */
object SettingsTags {
    const val SCREEN = "settings_screen"
    const val LIST = "settings_list"
    const val LOADING = "settings_loading"
    const val ERROR = "settings_error_screen"
    const val NOTICE = "settings_notice"
    const val NOTICE_RETRY = "settings_notice_retry"
    const val NOTICE_DISMISS = "settings_notice_dismiss"
    const val LAUNCH_ERROR = "settings_launch_error"
    const val LAUNCH_ERROR_DISMISS = "settings_launch_error_dismiss"

    const val GROUP_APP = "settings_group_app"
    const val GROUP_ACCOUNT = "settings_group_account"
    const val GROUP_CONNECTION = "settings_group_connection"
    const val GROUP_REGION = "settings_group_region"
    const val GROUP_ANDROID_VPN = "settings_group_android_vpn"
    const val GROUP_ADVANCED = "settings_group_advanced"
    const val ADVANCED_TOGGLE = "settings_advanced_toggle"

    fun groupToggle(group: SettingsGroup): String =
        "settings_group_toggle_" + group.name.lowercase()

    fun groupSummary(group: SettingsGroup): String =
        "settings_group_summary_" + group.name.lowercase()

    const val RELAY_TEST = "settings_relay_test"
    const val RELAY_RESULT = "settings_relay_result"
    const val RELAY_TOKEN_SET = "settings_relay_token_set"
    const val RELAY_TOKEN_CLEAR = "settings_relay_token_clear"
    const val REGION_GUIDE = "settings_region_guide"

    const val LANGUAGE_CONTROL = "settings_language_control"
    const val LANGUAGE_SYSTEM_NOTE = "settings_language_system_note"
    const val LANGUAGE_ERROR = "settings_language_error"
    const val LANGUAGE_RETRY = "settings_language_retry"

    fun languageOption(id: String): String = "settings_language_$id"

    const val APPEARANCE = "settings_appearance"
    const val GLASS_TOGGLE = "settings_glass_toggle"
    const val VERSION_APP = "settings_version_app"
    const val VERSION_ENGINE = "settings_version_engine"

    fun fontOption(id: String): String = "settings_font_$id"

    const val UPDATE_CHECK = "settings_update_check"
    const val UPDATE_STATUS = "settings_update_status"
    const val UPDATE_OPEN = "settings_update_open"
    const val UPDATE_INSTALL = "settings_update_install"
    const val UPDATE_RETRY = "settings_update_retry"

    const val NOTIFICATIONS_STATE = "settings_notifications_state"
    const val NOTIFICATIONS_OPEN = "settings_notifications_open"
    const val BATTERY_STATE = "settings_battery_state"
    const val BATTERY_OPEN = "settings_battery_open"
    const val ALWAYS_ON_STATE = "settings_always_on_state"
    const val ALWAYS_ON_OPEN = "settings_always_on_open"
    const val VPN_EXPLANATION = "settings_vpn_explanation"
    const val SPLIT_ROW = "settings_split_row"
    const val SPLIT_SUMMARY = "settings_split_summary"
    const val BYPASS_ROW = "settings_bypass_row"
    const val BYPASS_VALUE = "settings_bypass_value"
    const val BYPASS_SWITCH = "settings_bypass_switch"
    const val BYPASS_RECONNECT = "settings_bypass_reconnect"
    const val BYPASS_LOCKDOWN = "settings_bypass_lockdown"
    const val BYPASS_ERROR = "settings_bypass_error"

    const val CIDR_HINT = "settings_cidr_hint"
    const val CIDR_DNS_NOTE = "settings_cidr_dns_note"

    fun vpnSettings(key: String): String = "settings_vpn_settings_$key"

    const val DIALOG = "settings_dialog"
    const val DIALOG_FIELD = "settings_dialog_field"
    const val DIALOG_APPLY = "settings_dialog_apply"
    const val DIALOG_CANCEL = "settings_dialog_cancel"
    const val DIALOG_ERROR = "settings_dialog_error"

    fun themeOption(id: String): String = "settings_theme_$id"

    fun accentOption(id: String): String = "settings_accent_$id"

    fun row(key: String): String = "settings_row_$key"

    fun toggle(key: String): String = "settings_toggle_$key"

    fun value(key: String): String = "settings_value_$key"

    fun override(key: String): String = "settings_override_$key"

    fun reset(key: String): String = "settings_reset_$key"

    fun error(key: String): String = "settings_error_$key"

    fun applying(key: String): String = "settings_applying_$key"

    fun option(option: String): String = "settings_option_$option"
}
