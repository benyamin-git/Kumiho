package dev.benyamin.kumiho.ui.components

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class MenuPositionTest {
    private val window = IntSize(1080, 2400)

    @Test
    fun `ltr menu starts under the trigger with the anchor gap`() {
        val anchor = IntRect(left = 42, top = 300, right = 168, bottom = 426)
        val menu = IntSize(525, 630)

        assertEquals(
            IntOffset(42, 426 + 21),
            menuPopupPosition(
                anchor = anchor,
                window = window,
                content = menu,
                layoutDirection = LayoutDirection.Ltr,
                gap = 21,
                margin = 21,
            ),
        )
    }

    @Test
    fun `ltr menu right-aligns to a trigger near the trailing edge`() {
        val anchor = IntRect(left = 904, top = 300, right = 1030, bottom = 426)
        val menu = IntSize(525, 252)

        val position = menuPopupPosition(
            anchor = anchor,
            window = window,
            content = menu,
            layoutDirection = LayoutDirection.Ltr,
            gap = 21,
            margin = 21,
        )

        assertEquals(1030 - 525, position.x)
        assertEquals(426 + 21, position.y)
    }

    @Test
    fun `rtl menu mirrors its start edge to the right`() {
        val anchor = IntRect(left = 904, top = 300, right = 1030, bottom = 426)
        val menu = IntSize(525, 630)

        val position = menuPopupPosition(
            anchor = anchor,
            window = window,
            content = menu,
            layoutDirection = LayoutDirection.Rtl,
            gap = 21,
            margin = 21,
        )

        assertEquals(1030 - 525, position.x)
    }

    @Test
    fun `menu opens above its trigger when there is no room below`() {
        val anchor = IntRect(left = 42, top = 2200, right = 168, bottom = 2326)
        val menu = IntSize(525, 300)

        val position = menuPopupPosition(
            anchor = anchor,
            window = window,
            content = menu,
            layoutDirection = LayoutDirection.Ltr,
            gap = 21,
            margin = 21,
        )

        assertEquals(2200 - 21 - 300, position.y)
    }
}
