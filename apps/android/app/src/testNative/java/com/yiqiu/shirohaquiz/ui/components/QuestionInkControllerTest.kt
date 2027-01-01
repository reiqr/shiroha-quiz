package com.yiqiu.shirohaquiz.ui.components

import androidx.compose.ui.geometry.Offset
import com.yiqiu.shirohaquiz.importer.model.InkStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionInkControllerTest {
    @Test
    fun hidingStopsInputAndSurvivesSwitchingQuestionsUntilWritingResumes() {
        var visible = true
        fun open(strokes: List<InkStroke> = emptyList()) =
            QuestionInkController(strokes, visible, { visible = it }) { true }
        val first = open()
        first.changeEnabled(true)
        assertTrue(first.begin(Offset(10f, 10f), 100, 100, 1f, false, "stem"))
        first.move(Offset(50f, 50f), 100, 100, 1f, "stem")
        first.finish("stem")
        first.changeVisibility(false)
        assertFalse(first.enabled)
        assertFalse(first.begin(Offset(5f, 5f), 100, 100, 1f, false, "stem"))
        assertFalse(open().visible)
        val back = open(first.strokes)
        assertFalse(back.enabled)
        assertFalse(back.visible)
        assertEquals(1, back.strokes.size)
        back.changeEnabled(true)
        assertTrue(back.visible)
        back.changeEnabled(false)
        assertTrue(open().visible)
    }

    @Test
    fun anotherRegionCannotTakeOverAnActiveStroke() {
        val controller = QuestionInkController(emptyList()) { true }
        controller.changeEnabled(true)

        assertTrue(controller.begin(Offset(10f, 10f), 100, 100, 1f, false, "stem"))
        assertFalse(controller.begin(Offset(20f, 20f), 100, 100, 1f, false, "scratch"))
        controller.move(Offset(30f, 30f), 100, 100, 1f, "scratch")
        controller.finish("scratch")
        assertTrue(controller.strokes.isEmpty())

        controller.move(Offset(40f, 40f), 100, 100, 1f, "stem")
        controller.finish("stem")
        assertEquals(1, controller.strokes.size)
        assertEquals("stem", controller.strokes.single().anchor)
        assertEquals(2, controller.strokes.single().points.size)
    }
}
