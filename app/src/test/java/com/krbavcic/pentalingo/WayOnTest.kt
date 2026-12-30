package com.krbavcic.pentalingo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.krbavcic.pentalingo.content.MIDDLE_EGYPTIAN
import com.krbavcic.pentalingo.engine.Answer
import com.krbavcic.pentalingo.engine.MultipleChoice
import com.krbavcic.pentalingo.engine.Recording
import com.krbavcic.pentalingo.engine.Session
import com.krbavcic.pentalingo.engine.solution
import com.krbavcic.pentalingo.feature.lesson.LessonScreen
import com.krbavcic.pentalingo.feature.path.LessonSheet
import com.krbavcic.pentalingo.model.LessonRecord
import com.krbavcic.pentalingo.model.Progress
import com.krbavcic.pentalingo.model.ProgressFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The button that leads on is always on the screen and works, however small the phone or large the
 * text. In 0.8.0 and earlier a long explanation in large text squeezed Continue to nothing at the
 * foot of the screen, and the lesson could not go on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1200dp-h2400dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WayOnTest {
    @get:Rule
    val rule = createComposeRule()

    /** A screen in dp, less Android's own bars, and how much larger than normal its text is. */
    private data class Phone(val width: Int, val height: Int, val textScale: Float)

    // The app's largest text is 1.3 times normal, on top of the phone's own size: up to 2.
    private val phones = listOf(360 to 560, 360 to 640, 411 to 780).flatMap { (w, h) ->
        listOf(1f, 1.3f, 1.69f, 2f, 2.6f).map { Phone(w, h, it) }
    }
    private var phone by mutableStateOf(phones.first())
    private var page by mutableStateOf<@Composable () -> Unit>({})

    private val done = LessonRecord(completions = 1, bestAccuracy = 1.0, firstCompleted = 1L, lastCompleted = 1L)

    private fun open() = rule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(DENSITY, phone.textScale)) {
            Box(Modifier.size(phone.width.dp, phone.height.dp).testTag("phone"), contentAlignment = Alignment.BottomCenter) {
                key(phone, page) { page() }
            }
        }
    }

    /** Whether the button that says [text] is whole and on the screen. */
    private fun isWhole(text: String): Boolean {
        rule.waitForIdle()
        val screen = rule.onNodeWithTag("phone").fetchSemanticsNode().boundsInRoot
        val button = rule.onNodeWithText(text).fetchSemanticsNode()
        val top = button.positionInRoot.y
        return button.size.height >= 48 * DENSITY && top >= screen.top && top + button.size.height <= screen.bottom
    }

    /**
     * A sitting of a lesson that stands at a multiple choice on [itemId], everything before it
     * answered right. A lesson with much to teach takes more than one sitting to get there.
     */
    private fun at(lessonId: String, itemId: String): Session {
        val course = MIDDLE_EGYPTIAN
        var progress = Progress()
        for (sitting in 0L..20L) {
            val s = Session.forLesson(course, progress, course.lesson(lessonId)!!, 0L, seed = sitting, clock = { 0L })
            while (true) {
                val ex = s.advance() ?: break
                if (ex is MultipleChoice && ex.itemId == itemId) return s
                s.submit(ex.solution())
            }
            progress = Recording.apply(course, progress, s.result()).progress
        }
        error("$lessonId never asks $itemId")
    }

    @Test
    fun `Continue stays on the screen under a long explanation`() {
        open()
        val stuck = mutableListOf<String>()
        for (right in listOf(true, false)) for (p in phones) {
            val session = at("l91", "w:xntjjmntjw")
            val question = session.current as MultipleChoice
            session.submit(Answer.Pick(if (right) question.correct else (question.correct + 1) % question.choices.size))
            phone = p
            page = { LessonScreen(session, soundEffects = false, autoplay = false, onLeave = {}, onFinish = {}) }
            if (!isWhole("Continue")) stuck += "$p, answered ${if (right) "right" else "wrong"}" else {
                rule.onNodeWithText("Continue").performClick()
                rule.waitForIdle()
                assertNotEquals("Continue leads to the next question, on $p", question, session.current)
            }
        }
        assertEquals("Continue is off the screen", emptyList<String>(), stuck)
    }

    @Test
    fun `Start stays on the screen on every lesson's card`() {
        open()
        val course = MIDDLE_EGYPTIAN
        val stuck = mutableListOf<String>()
        val lessons = course.units.flatMap { it.lessons }
        for (p in listOf(phones.first { it.textScale == 1f }, phones.first { it.textScale == 1.69f }, phones.first { it.textScale == 2.6f })) {
            for ((i, lesson) in lessons.withIndex()) {
                val before = Progress(lessons = lessons.take(i).associate { it.id to done })
                phone = p
                page = { LessonSheet(course, before, lesson, onStart = {}) }
                rule.waitForIdle()
                val label = listOf("Start", "Continue").first { l -> rule.onAllNodes(hasText(l)).fetchSemanticsNodes().isNotEmpty() }
                if (!isWhole(label)) stuck += "$p ${lesson.id}"
            }
        }
        assertEquals("Start is off the screen", emptyList<String>(), stuck.take(8))
    }

    @Test
    fun `a lesson can be left`() {
        open()
        val stuck = phones.filter { p ->
            val session = at("l91", "w:xntjjmntjw")
            phone = p
            page = { LessonScreen(session, soundEffects = false, autoplay = false, onLeave = {}, onFinish = {}) }
            rule.waitForIdle()
            rule.onNodeWithContentDescription("Leave lesson").performClick()
            !isWhole("Keep going") || !isWhole("Leave")
        }
        assertEquals("a button is off the screen", emptyList<Phone>(), stuck)
    }

    @Test
    fun `the buttons of the restore sheet stay on the screen`() {
        open()
        val some = Progress(lessons = mapOf("l1" to done))
        val file = ProgressFile.of(some, "0.8.1", 0L)
        val stuck = phones.filter { p ->
            phone = p
            page = { RestoreSheet(file, some, onRestore = {}, onCancel = {}) }
            !isWhole("Add it to this device") || !isWhole("Cancel")
        }
        assertEquals("a button is off the screen", emptyList<Phone>(), stuck)
    }

    private companion object {
        const val DENSITY = 2f
    }
}
