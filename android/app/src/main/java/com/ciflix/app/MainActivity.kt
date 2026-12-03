package com.ciflix.app

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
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
                    CifliXNavHost()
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
