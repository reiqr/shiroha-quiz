package com.yiqiu.shirohaquiz.ai

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PromptTemplatesTest {
    @Test fun templatesAreIsolatedAndResettable() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("prompt_test", 0)
        val task = PromptTask.BATCH
        try {
            PromptTemplates.save(prefs, task, "先讲考点")
            PromptTemplates.load(prefs)
            val snapshot = PromptTemplates.text(task)
            assertEquals("先讲考点", snapshot)
            assertEquals(PromptTask.ASK.template, PromptTemplates.text(PromptTask.ASK))
            PromptTemplates.save(prefs, task, "逐项讲解")
            assertTrue(task.compose("JSON", snapshot).contains("先讲考点"))
            assertTrue(task.compose("JSON").contains("逐项讲解"))
            assertTrue(task.compose("JSON").endsWith("JSON"))
            assertThrows(IllegalArgumentException::class.java) {
                PromptTemplates.save(prefs, task, "字".repeat(4001))
            }
            PromptTemplates.save(prefs, task, task.template)
            assertTrue(prefs.all.isEmpty())
        } finally {
            PromptTemplates.reset(prefs)
        }
    }
}
