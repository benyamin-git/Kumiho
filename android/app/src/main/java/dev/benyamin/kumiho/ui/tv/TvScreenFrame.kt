package dev.benyamin.kumiho.ui.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.tv.components.TvPageHeader

/**
 * The one TV page frame: the ten-foot title above the shared phone screen
 * content, inside the shell's overscan frame. The phone screens stay the single
 * implementation; TV only adds the page heading its rail shell does not draw.
 */
@Composable
fun TvScreenFrame(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TvPageHeader(
            title = title,
            modifier = Modifier.padding(
                start = Dimens.ScreenPadding,
                top = Dimens.Space2,
                end = Dimens.ScreenPadding,
                bottom = Dimens.Space1,
            ),
        )
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            content()
        }
    }
}
