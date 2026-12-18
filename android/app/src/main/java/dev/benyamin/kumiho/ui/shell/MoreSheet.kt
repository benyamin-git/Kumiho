package dev.benyamin.kumiho.ui.shell

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.components.GlassSheetBody
import dev.benyamin.kumiho.ui.components.KumihoRow
import dev.benyamin.kumiho.ui.components.KumihoSectionHeader
import dev.benyamin.kumiho.ui.components.ProvideOverlayLocals
import dev.benyamin.kumiho.ui.components.destinationIcon
import dev.benyamin.kumiho.ui.components.glassScrimColor
import dev.benyamin.kumiho.ui.components.moreRouteIcon
import dev.benyamin.kumiho.ui.components.rememberOverlayLocals
import dev.benyamin.kumiho.ui.theme.KumihoSheetShape

/**
 * The More sheet. Pages outside the bottom bar sit here first, so Settings is
 * always reachable on a phone; Logs and Diagnostics follow as routes. Picking
 * anything closes the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreSheet(
    onDismiss: () -> Unit,
    onOpen: (MoreRoute) -> Unit,
    modifier: Modifier = Modifier,
    overflow: List<Destination> = emptyList(),
    onSelectTab: (Destination) -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val overlayLocals = rememberOverlayLocals()
    val scrimColor = glassScrimColor()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        shape = KumihoSheetShape,
        // The glass body paints the whole plate, including the handle, so the
        // Material surface itself stays transparent.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        scrimColor = scrimColor,
        dragHandle = null,
        // The plate owns the navigation-bar padding, so the Material column
        // does not add the safe-drawing inset a second time.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        // The sheet composes in its own window; re-provide the localized
        // context, configuration and layout direction captured outside it so
        // strings and RTL stay correct there.
        ProvideOverlayLocals(overlayLocals) {
            GlassSheetBody {
                KumihoSectionHeader(title = stringResource(R.string.more_title))
                overflow.forEach { destination ->
                    KumihoRow(
                        title = stringResource(destination.labelRes),
                        icon = destinationIcon(destination),
                        onClick = { onSelectTab(destination) },
                    )
                }
                MoreRoute.entries.forEach { route ->
                    KumihoRow(
                        title = stringResource(route.labelRes),
                        icon = moreRouteIcon(route),
                        onClick = { onOpen(route) },
                    )
                }
            }
        }
    }
}
