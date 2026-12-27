package com.yiqiu.shirohaquiz.state

import android.content.Context
import com.yiqiu.shirohaquiz.ui.screens.PracticeNextTimer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PracticeFeedbackTest {
    @Test fun preferenceDefaultsRemainSilentAndSavedSoundDoesNotChangeDelay() {
        val context: Context = RuntimeEnvironment.getApplication()
        assertEquals(PracticeFeedback(), PracticeFeedback.load(context))
        assertEquals(320, context.autoNextDelayMs())
        context.practiceFeedbackPrefs().edit().putInt("delayMs", 750).apply()
        val saved = PracticeFeedback(sound = true, volume = 37, crisp = true)
        saved.save(context)
        assertEquals(saved, PracticeFeedback.load(context))
        assertEquals(750, context.autoNextDelayMs())
    }

    @Test fun acceptsOnlyValidSecondsAndPreservesFractionalMilliseconds() {
        assertEquals(320, parseDelayMs("0.32"))
        assertEquals(1500, parseDelayMs("1,5"))
        assertEquals(0, parseDelayMs("0"))
        assertEquals(10000, parseDelayMs("10.00"))
        for (invalid in listOf("", "-1", "10.01", "1.234", "1e2", "NaN", "3.")) {
            assertNull(invalid, parseDelayMs(invalid))
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun cancellationAndReschedulingPreventStaleNavigation() = runTest {
        var index = 0
        val timer = PracticeNextTimer(this)
        timer.schedule(1000) { index++ }
        advanceTimeBy(999)
        timer.cancel()
        advanceUntilIdle()
        assertEquals(0, index)
        timer.schedule(1000) { index++ }
        timer.schedule(320) { index++ }
        advanceTimeBy(319)
        assertEquals(0, index)
        advanceUntilIdle()
        assertEquals(1, index)
    }
}
