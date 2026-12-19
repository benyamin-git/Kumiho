package dev.benyamin.kumiho.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoTheme
import dev.benyamin.kumiho.ui.theme.PaletteMapping
import dev.benyamin.kumiho.ui.theme.ThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The field's accessibility contract: the label sits inside the
 * BasicTextField decoration so it merges into the editable node's semantics,
 * and an invalid field exposes localized error semantics.
 */
class TextFieldsSemanticsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(label: String, isError: Boolean = false) {
        rule.setContent {
            KumihoTheme(
                colors = PaletteMapping.fromJson(
                    dev.benyamin.kumiho.go.mobile.Mobile.palette(
                        ThemeId.LIGHT.id,
                        KumihoAccent.BLUE.id,
                    ),
                    ThemeId.LIGHT,
                    KumihoAccent.BLUE,
                ),
            ) {
                KumihoTextField(
                    value = "",
                    onValueChange = {},
                    label = label,
                    isError = isError,
                    modifier = Modifier.testTag(FIELD_TAG),
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun theEditableFieldMergesItsLabelIntoAccessibilitySemantics() {
        val label = "Account email"
        show(label)

        val node = rule.onNodeWithTag(FIELD_TAG).fetchSemanticsNode()
        assertNotNull(
            "the field tag must resolve to the editable node",
            node.config.getOrNull(SemanticsProperties.EditableText),
        )
        val texts = node.config.getOrNull(SemanticsProperties.Text)
            .orEmpty()
            .map { it.text }
        assertTrue(
            "the editable field should expose its label text, was $texts",
            texts.any { it.equals(label, ignoreCase = true) },
        )
        assertNull(node.config.getOrNull(SemanticsProperties.Error))
    }

    @Test
    fun anInvalidFieldExposesErrorSemantics() {
        show(label = "Port", isError = true)

        val node = rule.onNodeWithTag(FIELD_TAG).fetchSemanticsNode()
        assertEquals(
            rule.activity.getString(R.string.field_error_invalid),
            node.config.getOrNull(SemanticsProperties.Error),
        )
    }

    private companion object {
        const val FIELD_TAG = "text_fields_semantics_field"
    }
}
