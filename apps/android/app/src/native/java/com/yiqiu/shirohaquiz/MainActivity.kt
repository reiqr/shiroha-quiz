package com.yiqiu.shirohaquiz

import android.os.Bundle
import android.content.ComponentCallbacks2
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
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
        QuizRepository.init(applicationContext)
        DocumentRecognitionManager.init(applicationContext)
        com.yiqiu.shirohaquiz.sync.webdav.WebDavAutoBackup.schedule(applicationContext)
        LauncherIconSwitcher.applyShirohaMode(applicationContext, QuizRepository.shirohaModeEnabled)
        applyStatusBarTheme(QuizRepository.darkThemeEnabled)
        setContent {
            val darkTheme = if (QuizRepository.followSystem) androidx.compose.foundation.isSystemInDarkTheme() else QuizRepository.darkThemeEnabled
            SideEffect {
                applyStatusBarTheme(darkTheme)
            }
            ShirohaQuizTheme(darkTheme = darkTheme) {
                ShirohaStartupGate {
                    ShirohaAppShell()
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

@Composable
private fun ShirohaStartupGate(
    content: @Composable () -> Unit
) {
    var showSplash by remember {
        mutableStateOf(QuizRepository.shirohaModeEnabled && QuizRepository.startupSplashEnabled)
    }
    var splashProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        if (showSplash) {
            splashProgress = 1f
            delay(ShirohaMotion.SplashHoldMillis.toLong())
            showSplash = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        content()
        AnimatedVisibility(
            visible = showSplash,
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
