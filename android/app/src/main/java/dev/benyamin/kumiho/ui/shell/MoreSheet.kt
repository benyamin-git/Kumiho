package dev.benyamin.kumiho.ui.shell

import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.components.GlassSheetBody
import dev.benyamin.kumiho.ui.components.KumihoRow
import dev.benyamin.kumiho.ui.components.KumihoSectionHeader
import dev.benyamin.kumiho.ui.components.destinationIcon
import dev.benyamin.kumiho.ui.components.glassSheetColor
import dev.benyamin.kumiho.ui.components.moreRouteIcon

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
    val localizedContext = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.large,
        containerColor = glassSheetColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        // The sheet composes in its own window; re-provide the localized
        // context captured above so stringResource stays Persian there.
        CompositionLocalProvider(LocalContext provides localizedContext) {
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
