package dev.benyamin.kumiho.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.data.AppLanguage
import dev.benyamin.kumiho.ui.components.GlassTier
import dev.benyamin.kumiho.ui.components.KumihoCard
import dev.benyamin.kumiho.ui.components.KumihoSwitch
import dev.benyamin.kumiho.ui.theme.AppFont
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoColors
import dev.benyamin.kumiho.ui.theme.KumihoLatinFontFamily
import dev.benyamin.kumiho.ui.theme.KumihoPersianFontFamily
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import dev.benyamin.kumiho.ui.theme.ThemeId
import dev.benyamin.kumiho.ui.theme.kumihoSectionLabelStyle

/**
 * The phone appearance block: the ClyTrade anatomy rebuilt for the phone. An
 * info line, the THEMES eyebrow, one live theme card per theme, then grouped
 * accent, font and glass panels. Every choice applies and persists immediately;
 * there is no save step and no separate page.
 */
@Composable
fun AppearanceSettings(
    state: SettingsAppState,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(SettingsTags.APPEARANCE),
    ) {
        Text(
            text = stringResource(R.string.settings_appearance_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = Dimens.Space5,
            ),
        )
        Row(
            modifier = Modifier.padding(
                horizontal = Dimens.ScreenPadding,
                vertical = Dimens.Space2,
            ),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.settings_appearance_info),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }

        SectionEyebrow(stringResource(R.string.settings_themes_eyebrow))
        Column(
            modifier = Modifier.padding(horizontal = Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space3),
        ) {
            ThemeId.entries.forEach { theme ->
                ThemeCard(
                    theme = theme,
                    palette = state.themePreviews[theme],
                    selected = theme == state.theme,
                    onSelect = actions.onThemeSelected,
                )
            }
        }

        AppearancePanel(
            title = stringResource(R.string.settings_accent_title),
            description = stringResource(R.string.settings_accent_description),
        ) {
            AccentGrid(
                accent = state.accent,
                palettes = state.accentPalettes,
                onSelect = actions.onAccentSelected,
            )
        }

        AppearancePanel(
            title = stringResource(R.string.settings_font_title),
            description = stringResource(R.string.settings_font_description),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Space2)) {
                AppFont.entries.forEach { font ->
                    FontChoice(
                        font = font,
                        selected = font == state.font,
                        onSelect = actions.onFontSelected,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        AppearancePanel {
            GlassRow(
                enabled = state.glassEnabled,
                onChanged = actions.onGlassChanged,
            )
        }
    }
}

/** A section label: uppercase tracked Latin, plain Persian. */
@Composable
private fun SectionEyebrow(text: String) {
    val persian = LocalAppLanguage.current == AppLanguage.PERSIAN
    Text(
        text = if (persian) text else text.uppercase(),
        style = if (persian) MaterialTheme.typography.labelMedium else kumihoSectionLabelStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            start = Dimens.ScreenPadding,
            end = Dimens.ScreenPadding,
            top = Dimens.Space4,
            bottom = Dimens.Space2,
        ),
    )
}

/** One grouped appearance panel: a glass sub panel, rung 2 when glass is off. */
@Composable
private fun AppearancePanel(
    title: String? = null,
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    KumihoCard(
        tier = GlassTier.Sub,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = Dimens.Space4,
            ),
        contentPadding = PaddingValues(Dimens.Space4),
    ) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Dimens.Space1),
                )
            }
        }
        Column(
            modifier = Modifier.padding(top = if (title != null) Dimens.Space3 else 0.dp),
            content = content,
        )
    }
}

/**
 * One theme card: a real miniature of the app in that theme's own tokens with
 * the active accent, then the name and one description line. The preview stays
 * solid in every mode, because it must show the actual theme.
 */
@Composable
private fun ThemeCard(
    theme: ThemeId,
    palette: KumihoColors?,
    selected: Boolean,
    onSelect: (ThemeId) -> Unit,
) {
    val house = LocalKumihoColors.current
    val border = if (selected) house.primaryLine else MaterialTheme.colorScheme.outlineVariant
    val fill = if (selected) house.primarySurface else MaterialTheme.colorScheme.surfaceContainerLow
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SettingsTags.themeOption(theme.id))
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = { onSelect(theme) },
            )
            // One radio node: the name and description are its label, and the
            // selected state comes from selectable, not the check glyph.
            .semantics(mergeDescendants = true) { },
        shape = MaterialTheme.shapes.medium,
        color = fill,
        border = BorderStroke(1.dp, border),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.Space3),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            if (palette != null) {
                ThemePreview(palette)
            } else {
                // Hold the preview's height until the engine palette lands, so
                // the cards never jump under the reader's finger.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .clearAndSetSemantics { },
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = themeLabel(theme),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = themeDescription(theme),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/** The decorative app miniature; the card label carries the meaning. */
@Composable
private fun ThemePreview(palette: KumihoColors) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.background)
            .padding(Dimens.Space2)
            .clearAndSetSemantics { },
        verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(palette.primary, CircleShape),
            )
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(2.dp)
                    .background(palette.onSurface.copy(alpha = 0.35f), RoundedCornerShape(1.dp)),
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(6.dp)
                    .background(palette.surfaceContainerHigh, RoundedCornerShape(2.dp)),
            )
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(palette.surfaceContainerLow, RoundedCornerShape(6.dp))
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(3.dp)
                        .background(palette.onSurface.copy(alpha = 0.50f), RoundedCornerShape(1.dp)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(3.dp)
                        .background(palette.onSurface.copy(alpha = 0.30f), RoundedCornerShape(1.dp)),
                )
                Spacer(modifier = Modifier.weight(1f))
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    listOf(
                        palette.primary,
                        palette.secondary,
                        palette.tertiary,
                        palette.primary,
                        palette.secondary,
                        palette.tertiary,
                    ).forEachIndexed { index, bar ->
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height((6 + index * 2).dp)
                                .background(bar, RoundedCornerShape(1.dp)),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .width(24.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .background(palette.surfaceContainerHigh, RoundedCornerShape(2.dp)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(palette.surfaceContainerHighest, RoundedCornerShape(2.dp)),
                )
            }
        }
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(8.dp)
                .background(palette.primary, RoundedCornerShape(4.dp)),
        )
    }
}

/** The six accents, three per row on a phone; each shows the real triads. */
@Composable
private fun AccentGrid(
    accent: KumihoAccent,
    palettes: Map<KumihoAccent, KumihoColors>,
    onSelect: (KumihoAccent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.Space2)) {
        KumihoAccent.entries.chunked(3).forEach { rowAccents ->
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Space2)) {
                rowAccents.forEach { option ->
                    AccentChoice(
                        accent = option,
                        palette = palettes[option] ?: LocalKumihoColors.current,
                        selected = option == accent,
                        onSelect = onSelect,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun AccentChoice(
    accent: KumihoAccent,
    palette: KumihoColors,
    selected: Boolean,
    onSelect: (KumihoAccent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val house = LocalKumihoColors.current
    val border = if (selected) house.primaryLine else MaterialTheme.colorScheme.outlineVariant
    val fill = if (selected) house.primarySurface else MaterialTheme.colorScheme.surfaceContainerLow
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = Dimens.TouchTarget)
            .testTag(SettingsTags.accentOption(accent.id))
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = { onSelect(accent) },
            )
            .semantics(mergeDescendants = true) { },
        shape = MaterialTheme.shapes.medium,
        color = fill,
        border = BorderStroke(1.dp, border),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.Space2),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                AccentDot(palette.primary, 24.dp)
                AccentDot(palette.secondary, 14.dp)
                AccentDot(palette.tertiary, 10.dp)
                Spacer(modifier = Modifier.weight(1f))
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Text(
                text = accentLabel(accent),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AccentDot(color: Color, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(color, CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    )
}

/** The App / System font cards, each leading with a real specimen. */
@Composable
private fun FontChoice(
    font: AppFont,
    selected: Boolean,
    onSelect: (AppFont) -> Unit,
    modifier: Modifier = Modifier,
) {
    val house = LocalKumihoColors.current
    val border = if (selected) house.primaryLine else MaterialTheme.colorScheme.outlineVariant
    val fill = if (selected) house.primarySurface else MaterialTheme.colorScheme.surfaceContainerLow
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = Dimens.TouchTarget)
            .testTag(SettingsTags.fontOption(font.id))
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = { onSelect(font) },
            )
            .semantics(mergeDescendants = true) { },
        shape = MaterialTheme.shapes.medium,
        color = fill,
        border = BorderStroke(1.dp, border),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.Space2),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(house.surfaceContainerLowest)
                    // The specimen is decorative: the font name below is the
                    // label, and TalkBack should not read "Aa 123" first.
                    .clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.settings_font_sample),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = specimenFamily(font),
                        fontWeight = FontWeight.Medium,
                    ),
                    color = house.onSurface,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = fontLabel(font),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun specimenFamily(font: AppFont): FontFamily = when {
    font == AppFont.SYSTEM -> FontFamily.Default
    LocalAppLanguage.current == AppLanguage.PERSIAN -> KumihoPersianFontFamily
    else -> KumihoLatinFontFamily
}

/** The Glass effects switch; the switch and this row stay opaque. */
@Composable
private fun GlassRow(
    enabled: Boolean,
    onChanged: (Boolean) -> Unit,
) {
    val title = stringResource(R.string.settings_glass_title)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.TouchTarget),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_glass_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        KumihoSwitch(
            checked = enabled,
            onCheckedChange = onChanged,
            modifier = Modifier
                .testTag(SettingsTags.GLASS_TOGGLE)
                .semantics { contentDescription = title },
        )
    }
}

@Composable
private fun themeLabel(theme: ThemeId): String {
    val res = SettingsCatalog.themeLabelRes(theme.id)
    return if (res != null) stringResource(res) else theme.label
}

@Composable
private fun themeDescription(theme: ThemeId): String = stringResource(
    when (theme) {
        ThemeId.LIGHT -> R.string.settings_theme_light_desc
        ThemeId.DARK -> R.string.settings_theme_dark_desc
        ThemeId.OLED -> R.string.settings_theme_oled_desc
    },
)

@Composable
private fun accentLabel(accent: KumihoAccent): String {
    val res = SettingsCatalog.accentLabelRes(accent.id)
    return if (res != null) stringResource(res) else accent.label
}

@Composable
private fun fontLabel(font: AppFont): String = stringResource(
    when (font) {
        AppFont.APP -> R.string.settings_font_app
        AppFont.SYSTEM -> R.string.settings_font_system
    },
)
