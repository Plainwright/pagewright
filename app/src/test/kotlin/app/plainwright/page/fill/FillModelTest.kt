package app.plainwright.page.fill

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FillModelTest {
    /** A Letter page whose crop box doesn't start at 0, 0, as many scanned and cropped PDFs have. */
    private fun page(rotation: Int) = PageGeometry(10f, 20f, 622f, 812f, rotation)

    /** Applies [m], as a PDF does, to a point on the shown page measured from its bottom-left corner. */
    private fun apply(m: FloatArray, x: Float, y: Float) = (m[0] * x + m[2] * y + m[4]) to (m[1] * x + m[3] * y + m[5])

    @Test fun quarterTurnsSwapWidthAndHeight() {
        assertEquals(612f to 792f, page(0).width to page(0).height)
        assertEquals(792f to 612f, page(90).width to page(90).height)
        assertEquals(612f to 792f, page(180).width to page(180).height)
        assertEquals(792f to 612f, page(270).width to page(270).height)
        assertEquals(792f to 612f, page(-90).width to page(-90).height)
        assertEquals(0, page(45).rotation)
    }

    @Test fun thePagesTopLeftCornerIsWhereTheTurnPutsIt() {
        // The page's own top-left corner, (10, 812).
        assertEquals(0f to 0f, page(0).toShown(10f, 812f))
        assertEquals(792f to 0f, page(90).toShown(10f, 812f))
        assertEquals(612f to 792f, page(180).toShown(10f, 812f))
        assertEquals(0f to 612f, page(270).toShown(10f, 812f))
    }

    @Test fun drawingThroughTheMatrixLandsWherePlaced() {
        for (rotation in listOf(0, 90, 180, 270)) {
            val geometry = page(rotation)
            val m = geometry.shownToPage()
            for ((u, v) in listOf(10f to 20f, 622f to 812f, 100f to 700f, 333f to 444f)) {
                val (x, yDown) = geometry.toShown(u, v)
                val (backU, backV) = apply(m, x, geometry.height - yDown)
                assertEquals("rotation $rotation", u, backU, 0.01f)
                assertEquals("rotation $rotation", v, backV, 0.01f)
            }
        }
    }

    @Test fun rectanglesComeOutWithTheirTopLeftCorner() {
        assertEquals(Box(40f, 92f, 200f, 20f), page(0).toShown(50f, 700f, 250f, 720f))
        assertEquals(Box(680f, 40f, 20f, 200f), page(90).toShown(50f, 700f, 250f, 720f))
    }

    @Test fun placedThingsStayOnThePage() {
        val geometry = page(0)
        assertEquals(0f to 0f, keepOnPage(-30f, -5f, 50f, 20f, geometry))
        assertEquals(562f to 772f, keepOnPage(600f, 900f, 50f, 20f, geometry))
        assertEquals(100f to 200f, keepOnPage(100f, 200f, 50f, 20f, geometry))
        // Something bigger than the page sits at its top-left corner.
        assertEquals(0f to 0f, keepOnPage(30f, 30f, 1000f, 1000f, geometry))
    }

    @Test fun tapsGoToTheNearestBoxWithinReach() {
        val boxes = listOf(Box(10f, 10f, 14f, 14f), Box(40f, 10f, 14f, 14f), Box(10f, 100f, 200f, 20f))
        assertEquals(boxes[0], nearestTo(boxes, 17f, 17f, 8f) { it })
        // Just outside the second tick box, but within a finger's reach of it.
        assertEquals(boxes[1], nearestTo(boxes, 58f, 17f, 8f) { it })
        assertNull(nearestTo(boxes, 120f, 60f, 8f) { it })
        // Overlapping boxes: the first in the list wins, so callers list the topmost first.
        val overlapping = listOf(Box(0f, 0f, 50f, 50f), Box(10f, 10f, 50f, 50f))
        assertEquals(overlapping[0], nearestTo(overlapping, 20f, 20f, 8f) { it })
    }

    @Test fun textSizesStepWithinLimits() {
        assertEquals(14f, TextLayout.step(12f, up = true))
        assertEquals(10f, TextLayout.step(12f, up = false))
        assertEquals(TextLayout.MAX_SIZE, TextLayout.step(TextLayout.MAX_SIZE, up = true))
        assertEquals(TextLayout.MIN_SIZE, TextLayout.step(TextLayout.MIN_SIZE + 1f, up = false))
    }

    @Test fun copiesAreNamedForWhatWasDone() {
        assertEquals("Lease (filled).pdf", filledCopyName("Lease.pdf", signedOnly = false))
        assertEquals("Lease (signed).pdf", filledCopyName("Lease.PDF", signedOnly = true))
        assertEquals("Document (filled).pdf", filledCopyName("  ", signedOnly = false))
    }

    @Test fun fontSizesComeFromTheDefaultAppearance() {
        assertEquals(9f, fontSize("/Helv 9 Tf 0 g"))
        assertEquals(10.5f, fontSize("0 g /TiRo 10.5 Tf"))
        assertEquals(0f, fontSize("/Helv 0 Tf 0 g"))
        assertEquals(0f, fontSize("0 g"))
        assertEquals(0f, fontSize(null))
    }

    @Test fun switchingFontsKeepsSizeAndColour() {
        assertEquals("/F1 9 Tf 0 0 1 rg", withFont("/Helv 9 Tf 0 0 1 rg", "F1"))
        assertEquals("0 g /F1 0 Tf", withFont("0 g /Helv 0 Tf", "F1"))
        assertEquals("/F1 0 Tf 0 g", withFont("", "F1"))
        assertEquals("/F1 0 Tf 1 0 0 rg", withFont("1 0 0 rg", "F1"))
    }

    @Test fun typedTextLosesTabsAndInvisibleCharacters() {
        assertEquals(listOf("a b", "c"), printableLines("a\tb\r\nc"))
        assertEquals(listOf("bell"), printableLines("be\u0007ll"))
    }

    @Test fun placedTextGrowsWithItsLines() {
        val one = PlacedText(1, 0, 10f, 10f, "Hello", size = 10f)
        val two = one.copy(text = "Hello\nthere, friend")
        assertTrue(two.box.height > one.box.height)
        assertTrue(two.box.width > one.box.width)
    }

    @Test fun inkKeepsItsShapeWhenSavedAndRead() {
        val ink = Ink.fromDrawing(
            listOf(listOf(InkPoint(100f, 50f), InkPoint(300f, 90f)), listOf(InkPoint(150f, 70f))),
            lineWidth = 8f,
        )!!
        // 200 drawn plus half a line either side is 208 wide; 40 plus 8 is 48 high.
        assertEquals(48f / 208f, ink.aspect, 0.0001f)
        assertEquals(8f / 208f, ink.line, 0.0001f)
        assertEquals(InkPoint(4f / 208f, 4f / 208f), ink.strokes[0][0])

        val back = Ink.decode(ink.encode())!!
        assertEquals(ink.strokes.size, back.strokes.size)
        assertEquals(ink.aspect, back.aspect, 0.0001f)
        back.strokes.flatten().zip(ink.strokes.flatten()).forEach { (a, b) ->
            assertEquals(b.x, a.x, 0.0001f)
            assertEquals(b.y, a.y, 0.0001f)
        }
    }

    @Test fun anUprightLineStillHasAWidth() {
        val ink = Ink.fromDrawing(listOf(listOf(InkPoint(50f, 0f), InkPoint(50f, 100f))), lineWidth = 0f)!!
        assertEquals(4f, ink.aspect, 0.001f)
    }

    @Test fun nothingDrawnIsNoSignature() {
        assertNull(Ink.fromDrawing(emptyList(), 4f))
        assertNull(Ink.fromDrawing(listOf(emptyList()), 4f))
    }

    @Test fun damagedSignatureFilesAreRefused() {
        assertNull(Ink.decode(""))
        assertNull(Ink.decode("PageWright ink 1\n0.5 0.01\n1,2 3"))
        assertNull(Ink.decode("PageWright ink 1\n-1 0.01\n1,2"))
        assertNull(Ink.decode("Something else\n0.5 0.01\n1,2"))
        assertNull(Ink.decode("PageWright ink 1\nNaN 0.01\n1,2"))
    }

    @Test fun strokesBecomeSmoothCurves() {
        val dot = smoothPath(listOf(InkPoint(1f, 1f)))
        assertEquals(listOf(PathStep.MoveTo(1f, 1f), PathStep.LineTo(1f, 1f)), dot)

        val curve = smoothPath(listOf(InkPoint(0f, 0f), InkPoint(2f, 0f), InkPoint(2f, 2f), InkPoint(4f, 2f)))
        assertEquals(PathStep.MoveTo(0f, 0f), curve.first())
        assertEquals(PathStep.LineTo(4f, 2f), curve.last())
        assertEquals(2, curve.count { it is PathStep.CubicTo })
        // Each curve ends half-way between two drawn points.
        assertEquals(2f, (curve[2] as PathStep.CubicTo).x)
        assertEquals(1f, (curve[2] as PathStep.CubicTo).y)
    }

    @Test fun pointsTooCloseTogetherAreDropped() {
        val points = listOf(InkPoint(0f, 0f), InkPoint(0.2f, 0.1f), InkPoint(3f, 3f), InkPoint(3.1f, 3f), InkPoint(3.2f, 3f))
        assertEquals(listOf(InkPoint(0f, 0f), InkPoint(3f, 3f), InkPoint(3.2f, 3f)), thinOut(points, 1f))
    }
}
