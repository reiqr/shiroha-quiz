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
    @Test fun bothKeyFormatsSurviveUpgradeAndResetsDoNotReviveOlderValues() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("upgrade_test", 0)
        prefs.edit().putString("prompt_ASK", "旧问答").putString("prompt_REFACTOR", "旧导入")
            .putString("prompt_template_BATCH", "新批量").putString("prompt_template_ASK", "新问答")
            .putString("prompt_SINGLE", "旧单题").putString("prompt_template_REVIEW", "新核对").commit()
        try {
            PromptTemplates.load(prefs)
            assertEquals("新问答", PromptTemplates.text(PromptTask.ASK))
            assertEquals("旧导入", PromptTemplates.text(PromptTask.IMPORT))
            assertEquals("旧单题", PromptTemplates.text(PromptTask.SINGLE))
            assertEquals("新批量", PromptTemplates.text(PromptTask.BATCH))
            assertEquals("新核对", PromptTemplates.text(PromptTask.REVIEW))
            PromptTemplates.save(prefs, PromptTask.ASK, PromptTask.ASK.template)
            PromptTemplates.save(prefs, PromptTask.IMPORT, "导入修订")
            PromptTemplates.load(prefs)
            assertEquals(PromptTask.ASK.template, PromptTemplates.text(PromptTask.ASK))
            assertEquals("导入修订", prefs.getString("prompt_template_IMPORT", null))
            assertEquals("旧单题", PromptTemplates.text(PromptTask.SINGLE))
        } finally {
            PromptTemplates.reset(prefs)
        }
        PromptTemplates.load(prefs)
        assertTrue(PromptTemplates.overrides.isEmpty())
    }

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
