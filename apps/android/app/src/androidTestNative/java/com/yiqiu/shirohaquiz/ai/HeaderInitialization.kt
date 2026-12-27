package com.yiqiu.shirohaquiz.ai

/** Runs in the native instrumentation APK. No server, key store or network needed. */
internal fun verifyHeaderInitializationOnAndroid() {
    check(AiHeaders.validate(emptyList()).isEmpty())
    val values = AiHeaders.validate(listOf("X-Example" to "{{session_id}}/{{api_key}}/{{app_version}}"))
    val request = AiHeaders.applyTo(okhttp3.Request.Builder().url("https://example.invalid/"),
        values, "sample", "session").build()
    check(request.header("X-Example") == "session/sample/" + com.yiqiu.shirohaquiz.BuildConfig.VERSION_NAME)
    check(runCatching { AiHeaders.validate(listOf("X-Example" to "{{unknown}}")) }
        .exceptionOrNull() is IllegalArgumentException)
}
