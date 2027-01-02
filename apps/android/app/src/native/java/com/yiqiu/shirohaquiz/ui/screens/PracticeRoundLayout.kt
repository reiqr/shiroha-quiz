package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.theme.ShirohaDimens
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing

@Composable
internal fun PracticeViewport(
    modifier: Modifier,
    running: Boolean,
    scroll: ScrollState,
    pinActions: Boolean,
    content: @Composable (wide: Boolean, fixed: Boolean) -> Unit
) {
    // The shell has already deducted navigation, insets and the task capsule.
    BoxWithConstraints(modifier) {
        val usable = maxWidth - ShirohaSpacing.Xl * 2 - ShirohaSpacing.Lg
        val wide = running && maxHeight >= 440.dp && usable >= 800.dp &&
            (usable * .42f - ShirohaSpacing.Xl * 2) / LocalDensity.current.fontScale >= 290.dp
        val fixed = running && pinActions && !wide
        Column(
            modifier = Modifier.fillMaxSize()
                .then(when {
                    wide -> Modifier
                    fixed -> Modifier.navigationBarsPadding().imePadding()
                    else -> Modifier.verticalScroll(scroll)
                })
                .padding(
                    start = ShirohaSpacing.Xl, top = ShirohaSpacing.Sm,
                    end = ShirohaSpacing.Xl, bottom = if (fixed) ShirohaSpacing.Sm else ShirohaDimens.PageBottomPadding
                ),
            verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
        ) { content(wide, fixed) }
    }
}

@Composable
internal fun PracticeRoundLayout(
    wide: Boolean,
    questionModifier: Modifier,
    questionScroll: ScrollState,
    reviewScroll: ScrollState,
    progress: @Composable () -> Unit,
    inkTools: @Composable () -> Unit,
    question: @Composable ColumnScope.() -> Unit,
    review: @Composable ColumnScope.() -> Unit,
    fixedHeader: (@Composable () -> Unit)? = null,
    fixedActions: (@Composable () -> Unit)? = null,
    shortcuts: @Composable () -> Unit
) {
    val gap = Arrangement.spacedBy(ShirohaSpacing.Lg)
    if (!wide) {
        val body: @Composable () -> Unit = {
            fixedHeader?.invoke()
            progress()
            inkTools()
            GlassCard(modifier = questionModifier) {
                question()
                review()
            }
            shortcuts()
        }
        if (fixedActions == null) {
            Column(verticalArrangement = gap) { body() }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(questionScroll), verticalArrangement = gap) {
                    body()
                }
                Column(Modifier.fillMaxWidth().testTag("practice_fixed_actions"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) { fixedActions() }
            }
        }
        return
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = gap) {
        Column(
            Modifier.weight(.58f).testTag("practice_question_pane").verticalScroll(questionScroll),
            verticalArrangement = gap
        ) {
            inkTools()
            GlassCard(modifier = questionModifier, content = question)
        }
        Column(Modifier.weight(.42f), verticalArrangement = gap) {
            Column(
                Modifier.weight(1f).fillMaxWidth().testTag("practice_review_pane").verticalScroll(reviewScroll),
                verticalArrangement = gap
            ) {
                progress()
                GlassCard(content = review)
            }
            shortcuts()
        }
    }
}
