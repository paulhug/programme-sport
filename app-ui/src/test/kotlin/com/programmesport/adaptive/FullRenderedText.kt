package com.programmesport.adaptive

import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.*

/** Paragraph width can retain the parent's maximum after a Text wraps to its intrinsic width.
 * Check rendered lines and consumed characters; hasVisualOverflow alone mislabels short text.
 */
internal fun assertFullRenderedText(label: String, layout: TextLayoutResult) {
    val detail = "$label: ${layout.layoutInput.text} size=${layout.size}"
    assertFalse(detail, layout.didOverflowHeight)
    assertFalse(detail, layout.multiParagraph.didExceedMaxLines)
    assertTrue(detail, layout.lineCount > 0)
    assertEquals(detail, layout.layoutInput.text.length, layout.getLineEnd(layout.lineCount - 1))
    repeat(layout.lineCount) { line ->
        assertFalse(detail, layout.isLineEllipsized(line))
        // Half a pixel permits rounding between floating paragraph metrics and integer layout size.
        assertTrue(detail, layout.getLineLeft(line) >= -0.5f)
        assertTrue(detail, layout.getLineRight(line) <= layout.size.width + 0.5f)
        assertTrue(detail, layout.getLineBaseline(line) >= 0f)
        assertTrue(detail, layout.getLineBottom(line) <= layout.size.height + 0.5f)
    }
}
