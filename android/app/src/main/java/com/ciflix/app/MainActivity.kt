package com.ciflix.app

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.fragment.app.FragmentActivity
import com.ciflix.app.ui.navigation.CifliXNavHost
import com.ciflix.app.ui.theme.CifliXTheme
import dagger.hilt.android.AndroidEntryPoint

class PipController(
    val isSupported: Boolean,
    private val inPipProvider: () -> Boolean,
    private val onSetActivePlayerPlaying: (Boolean) -> Unit,
    private val onEnterPip: () -> Unit
) {
    fun isInPipMode(): Boolean = inPipProvider()
    fun setActivePlayerPlaying(active: Boolean) = onSetActivePlayerPlaying(active)
    fun enterPip() = onEnterPip()
}

val LocalPipController = compositionLocalOf<PipController?> { null }

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private var isInPipModeState by mutableStateOf(false)
    private var isPlayerScreenPlaying by mutableStateOf(false)

    private val pipController = PipController(
        isSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
        inPipProvider = { isInPipModeState },
        onSetActivePlayerPlaying = { active -> isPlayerScreenPlaying = active },
        onEnterPip = { enterPictureInPictureIfSupported() }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )
        super.onCreate(savedInstanceState)

        setContent {
            CifliXTheme {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalPipController provides pipController
                ) {
                    var showSplash by remember { mutableStateOf(true) }
                    LaunchedEffect(Unit) {
                        delay(2150)
                        showSplash = false
                    }
                    if (showSplash) {
                        CifliXSplashScreen()
                    } else {
                        CifliXNavHost()
                    }
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isPlayerScreenPlaying && !isInPipModeState) {
            enterPictureInPictureIfSupported()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    private fun enterPictureInPictureIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }
}

@Composable
private fun CifliXSplashScreen() {
    val xAlpha = remember { Animatable(0f) }
    val xScaleY = remember { Animatable(0.08f) }
    val xScaleX = remember { Animatable(1.22f) }
    val xOffsetY = remember { Animatable(18f) }
    val xOffsetX = remember { Animatable(-58f) }
    val wordAlpha = remember { Animatable(0f) }
    val wordOffsetX = remember { Animatable(-14f) }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { xAlpha.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
            launch { xScaleY.animateTo(1f, tween(720, easing = FastOutSlowInEasing)) }
            launch { xScaleX.animateTo(1f, tween(720, easing = FastOutSlowInEasing)) }
            launch { xOffsetY.animateTo(0f, tween(720, easing = FastOutSlowInEasing)) }
        }
        delay(140)
        coroutineScope {
            launch { wordAlpha.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
            launch { wordOffsetX.animateTo(0f, tween(520, easing = FastOutSlowInEasing)) }
            launch { xOffsetX.animateTo(0f, tween(520, easing = FastOutSlowInEasing)) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ComposeColor(0xFF050505)),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Text(
                    text = "Cifli",
                    color = ComposeColor.White,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2.2).sp,
                    modifier = Modifier.graphicsLayer {
                        alpha = wordAlpha.value
                        translationX = wordOffsetX.value
                    }
                )
                Text(
                    text = "X",
                    color = ComposeColor(0xFFF2B632),
                    fontSize = 54.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-2).sp,
                    modifier = Modifier.graphicsLayer {
                        alpha = xAlpha.value
                        scaleX = xScaleX.value
                        scaleY = xScaleY.value
                        translationY = xOffsetY.value
                        translationX = xOffsetX.value
                    }
                )
            }
        }
    }
}
