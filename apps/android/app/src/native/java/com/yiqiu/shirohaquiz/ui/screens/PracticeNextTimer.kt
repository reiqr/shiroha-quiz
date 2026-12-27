package com.yiqiu.shirohaquiz.ui.screens

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class PracticeNextTimer(private val scope: CoroutineScope) {
    private var pending: Job? = null

    fun schedule(delayMs: Int, advance: () -> Unit) {
        cancel()
        pending = scope.launch {
            delay(delayMs.toLong())
            advance()
        }
    }

    fun cancel() {
        pending?.cancel()
        pending = null
    }
}
