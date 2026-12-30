package ai.opencode.feature.drawer.list

import ai.opencode.core.testing.TestIsolationRule
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/**
 * A drawer title that overruns its row fades at its own end and keeps its start in view, in either
 * layout direction.
 */
class DrawerTitleFadeTests {
    @get:Rule val isolation = TestIsolationRule()

    private val english = "Streaming Markdown Profiling with Instruments and signposts"
    private val hebrew = "שלום עולם זוהי כותרת ארוכה מאוד של שיחה שלא נכנסת בשורה"

    @Test
    fun writingDirectionFollowsTheFirstStrongCharacter() {
        assertEquals(LayoutDirection.Ltr, DrawerListTitle.writingDirection(english))
        assertEquals(LayoutDirection.Rtl, DrawerListTitle.writingDirection(hebrew))
        assertEquals(LayoutDirection.Rtl, DrawerListTitle.writingDirection("42 — $hebrew"))
        assertEquals(LayoutDirection.Rtl, DrawerListTitle.writingDirection("مرحبا"))
        assertNull(DrawerListTitle.writingDirection("123 …"))
    }

    @Test
    fun englishShowsItsStartAndFadesOnTheRight() {
        for (layoutRTL in listOf(false, true)) {
            val (x, clearEnd) = laidOut(english, naturalWidth = LONG, layoutRTL = layoutRTL)
            assertEquals("The title's first words are on the left (rtl=$layoutRTL)", 0, x)
            assertEquals("It fades out at the right edge (rtl=$layoutRTL)", DrawerListTitle.ClearEnd.Right, clearEnd)
        }
    }

    @Test
    fun hebrewShowsItsStartAndFadesOnTheLeft() {
        for (layoutRTL in listOf(false, true)) {
            val (x, clearEnd) = laidOut(hebrew, naturalWidth = LONG, layoutRTL = layoutRTL)
            assertEquals("The title's first words are on the right (rtl=$layoutRTL)", WIDTH, x + LONG)
            assertEquals("It fades out at the left edge (rtl=$layoutRTL)", DrawerListTitle.ClearEnd.Left, clearEnd)
        }
    }

    @Test
    fun aShortTitleIsUnfaded() {
        val (x, clearEnd) = laidOut("Short title", naturalWidth = 80, layoutRTL = false)
        assertEquals(0, x)
        assertNull(clearEnd)
    }

    private fun laidOut(text: String, naturalWidth: Int, layoutRTL: Boolean): Pair<Int, DrawerListTitle.ClearEnd?> {
        val titleRTL = DrawerListTitle.isRightToLeft(text, layoutRTL)
        return DrawerListTitle.placement(naturalWidth, WIDTH, overflows = naturalWidth > WIDTH, titleRTL = titleRTL, layoutRTL = layoutRTL)
    }

    private companion object {
        const val WIDTH = 200
        const val LONG = 480
    }
}
