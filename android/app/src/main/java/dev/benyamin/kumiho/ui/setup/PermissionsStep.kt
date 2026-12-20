package dev.benyamin.kumiho.ui.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.components.GlassTier
import dev.benyamin.kumiho.ui.components.KumihoStatusChip
import dev.benyamin.kumiho.ui.components.KumihoTonalButton
import dev.benyamin.kumiho.ui.components.StatusTone
import dev.benyamin.kumiho.ui.components.glassTier
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors

/**
 * Step 3: the two Android permissions, each with its real state and an action
 * only when the OS still needs something. A denial is shown in place and never
 * blocks Continue (A13); nothing claims a grant the OS has not given.
 */
@Composable
fun PermissionsStep(
    permissions: PermissionState,
    onRequestVpn: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(SetupTags.PERMISSIONS_STEP),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space4),
    ) {
        Text(
            text = stringResource(R.string.permissions_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.permissions_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = LocalKumihoColors.current.primarySurface,
            border = BorderStroke(1.dp, LocalKumihoColors.current.primaryLine),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = Dimens.Space3),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(20.dp),
                )
                Text(
                    text = stringResource(R.string.permissions_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassTier(GlassTier.Sub, MaterialTheme.shapes.medium),
        ) {
            PermissionRow(
                icon = R.drawable.ic_shield,
                title = stringResource(R.string.permissions_vpn_title),
                text = stringResource(R.string.permissions_vpn_text),
                granted = permissions.vpnConsentGranted,
                grantedLabel = stringResource(R.string.permissions_vpn_granted),
                missingLabel = stringResource(R.string.permissions_vpn_missing),
                statusTag = SetupTags.PERMISSIONS_VPN_STATUS,
            ) {
                if (!permissions.vpnConsentGranted) {
                    KumihoTonalButton(
                        onClick = onRequestVpn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.TouchTarget)
                            .testTag(SetupTags.PERMISSIONS_VPN_ACTION),
                    ) {
                        Text(
                            text = stringResource(R.string.permissions_vpn_action),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = stringResource(R.string.permissions_vpn_denied),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = LocalKumihoColors.current.outlineSoft)
            PermissionRow(
                icon = R.drawable.ic_bell,
                title = stringResource(R.string.permissions_notifications_title),
                text = stringResource(R.string.permissions_notifications_text),
                granted = permissions.notificationsGranted,
                grantedLabel = stringResource(R.string.permissions_notifications_granted),
                missingLabel = stringResource(R.string.permissions_notifications_missing),
                statusTag = SetupTags.PERMISSIONS_NOTIFICATIONS_STATUS,
            ) {
                if (!permissions.notificationsGranted) {
                    if (permissions.notificationsRuntimeRequired) {
                        KumihoTonalButton(
                            onClick = onRequestNotifications,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Dimens.TouchTarget)
                                .testTag(SetupTags.PERMISSIONS_NOTIFICATIONS_ACTION),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_bell),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.permissions_notifications_action),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = Dimens.Space2),
                            )
                        }
                    }
                    TextButton(
                        onClick = onOpenNotificationSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.TouchTarget)
                            .testTag(SetupTags.PERMISSIONS_NOTIFICATIONS_SETTINGS),
                    ) {
                        Text(stringResource(R.string.permissions_notifications_settings))
                    }
                    Text(
                        text = stringResource(R.string.permissions_notifications_denied),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: Int,
    title: String,
    text: String,
    granted: Boolean,
    grantedLabel: String,
    missingLabel: String,
    statusTag: String,
    actions: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.Space4, vertical = Dimens.Space3),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .glassTier(GlassTier.Tile, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            KumihoStatusChip(
                tone = if (granted) StatusTone.Profit else StatusTone.Warning,
                label = if (granted) grantedLabel else missingLabel,
                modifier = Modifier.testTag(statusTag),
            )
        }
        actions()
    }
}
