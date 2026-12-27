package com.yiqiu.shirohaquiz

import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import com.yiqiu.shirohaquiz.sync.webdav.WebDavAutoBackup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.content.ComponentCallbacks2
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.yiqiu.shirohaquiz.document.DocumentRecognitionManager
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.app.ShirohaAppShell
import com.yiqiu.shirohaquiz.ui.components.clearMathRenderCaches
import com.yiqiu.shirohaquiz.ui.theme.ShirohaMotion
import com.yiqiu.shirohaquiz.ui.theme.ShirohaQuizTheme
import com.yiqiu.shirohaquiz.util.LauncherIconSwitcher
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val started = SystemClock.elapsedRealtime()
        setContent {
            ShirohaStartupGate(started) {
                val dark = if (QuizRepository.followSystem) androidx.compose.foundation.isSystemInDarkTheme() else QuizRepository.darkThemeEnabled
                SideEffect { applyStatusBarTheme(dark) }
                ShirohaQuizTheme(darkTheme = dark) { ShirohaAppShell() }
                LaunchedEffect(Unit) {
                    withFrameNanos { }
                    reportFullyDrawn()
                    logStartup("home", started)
                    withContext(Dispatchers.IO) {
                        WebDavAutoBackup.schedule(applicationContext)
                        LauncherIconSwitcher.applyShirohaMode(applicationContext, QuizRepository.shirohaModeEnabled)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        clearMathRenderCaches()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) clearMathRenderCaches()
    }

    private fun applyStatusBarTheme(darkTheme: Boolean) {
        window.statusBarColor = if (darkTheme) {
            Color(0xFF0E1627).toArgb()
        } else {
            Color(0xFFF7F9FF).toArgb()
        }
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !darkTheme
    }
}

private fun logStartup(stage: String, started: Long) {
    if (BuildConfig.DEBUG) Log.d("ShirohaStartup", "$stage +${SystemClock.elapsedRealtime() - started}ms")
}

@Composable
private fun ShirohaStartupGate(started: Long, content: @Composable () -> Unit) {
    val app = LocalContext.current.applicationContext
    var attempt by remember { mutableStateOf(0) }
    var error by remember(attempt) { mutableStateOf<String?>(null) }
    var ready by remember { mutableStateOf(false) }
    var showSplash by remember(attempt) { mutableStateOf(false) }
    var startupDark by remember { mutableStateOf<Boolean?>(null) }
    var splashProgress by remember(attempt) { mutableFloatStateOf(0f) }

    LaunchedEffect(attempt) {
        var stage = "题库和学习记录"
        val ui = this
        try {
            withContext(Dispatchers.IO) {
                QuizRepository.init(app) { enabled, dark ->
                    logStartup("preferences", started)
                    ui.launch {
                        startupDark = dark
                        showSplash = enabled
                    }
                }
                logStartup("repository", started)
                stage = "文档识别"
                DocumentRecognitionManager.init(app)
                logStartup("documents", started)
            }
            ready = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.e("ShirohaStartup", "$stage: ${failure.javaClass.simpleName}")
            showSplash = false
            error = "$stage 加载失败，请重试。"
        }
    }

    // The artwork and data load run concurrently. Slow restores get no extra hold.
    var holdFinished by remember(attempt) { mutableStateOf(false) }
    LaunchedEffect(showSplash, attempt) {
        if (showSplash) {
            splashProgress = 1f
            delay(ShirohaMotion.SplashHoldMillis.toLong())
            holdFinished = true
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        if (ready) content() else {
            var slow by remember(attempt) { mutableStateOf(false) }
            LaunchedEffect(attempt) {
                delay(500)
                slow = true
            }
            val dark = startupDark ?: androidx.compose.foundation.isSystemInDarkTheme()
            Column(
                Modifier.fillMaxSize().background(if (dark) Color(0xFF0E1627) else Color(0xFFF4F6FB)),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if ((!showSplash && slow) || error != null) {
                    Text(error ?: "正在加载题库…", color = if (dark) Color.White else Color(0xFF3D6096))
                    if (error != null) Button(onClick = { attempt++ }) { Text("重试") }
                    else LinearProgressIndicator(Modifier.padding(top = 16.dp).width(160.dp))
                }
            }
        }
        AnimatedVisibility(
            visible = showSplash && !(ready && holdFinished),
            enter = EnterTransition.None,
            exit = fadeOut(animationSpec = tween(durationMillis = ShirohaMotion.SplashFadeMillis))
        ) {
            ShirohaSplashArtwork(splashProgress)
        }
    }
}

@Composable
private fun ShirohaSplashArtwork(progress: Float) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(horizontal = 12.dp, vertical = 16.dp)
    ) {
        val compact = maxHeight < 520.dp
        val titleSize = if (maxWidth < 320.dp || compact) 32.sp else 38.sp
        val progressWidth = (maxWidth * 0.6f).coerceAtMost(240.dp)
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(R.drawable.splash_butterfly),
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(0.84f),
                    contentScale = ContentScale.Fit
                )
            }
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color(0xFF3D6096))) { append("Shiroha") }
                    withStyle(SpanStyle(color = Color(0xFFDF8CA9))) { append("Quiz") }
                },
                fontSize = titleSize,
                letterSpacing = (-1.8).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.padding(top = if (compact) 4.dp else 12.dp)
            )
            Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
            Text(
                text = "让自律成为习惯，让成长看得见",
                color = Color(0xFF526F9F),
                fontSize = if (compact) 12.sp else 14.sp,
                lineHeight = if (compact) 16.sp else 20.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(if (compact) 10.dp else 18.dp))
            ShirohaSplashProgressBar(
                progress = progress,
                modifier = Modifier.width(progressWidth).height(if (compact) 10.dp else 14.dp)
            )
            Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
            Text(
                text = "正在加载中…",
                color = Color(0xFF65738B),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = if (compact) 8.dp else 28.dp)
            )
        }
    }
}

@Composable
private fun ShirohaSplashProgressBar(progress: Float, modifier: Modifier) {
    val shape = RoundedCornerShape(50)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = ShirohaMotion.SplashHoldMillis),
        label = "splashProgress"
    )

    Box(
        modifier = modifier.progressSemantics(animatedProgress)
            .clip(shape)
            .background(Color(0xFFE8EFFA))
    ) {
        if (animatedProgress > 0f) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(animatedProgress).clip(shape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFFFF6EA7), Color(0xFFFFA9CF))))
            )
        }
    }
}
