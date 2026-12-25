package com.sophia.music

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.sophia.music.ui.shell.SophiaShell
import com.sophia.music.ui.shell.Incoming
import com.sophia.music.ui.theme.SophiaColors
import com.sophia.music.ui.theme.SophiaTheme

class MainActivity : ComponentActivity() {
    companion object {
        /** Set by the playback notification: open straight to Now Playing. */
        const val OPEN_PLAYER = "open_player"

        /** Set by the update notification: install the new version. */
        const val OPEN_UPDATE = "open_update"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        // Hold the splash until the settings are read, so the right first screen shows
        splash.setKeepOnScreenCondition { !graph.settings.ready.value }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) Incoming.value = intent
        graph.updater.start()
        setContent {
            val prefs by graph.settings.prefs.collectAsState()
            SophiaTheme(if (prefs.pureBlack) SophiaColors.PureBlack else SophiaColors()) {
                SophiaShell()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Incoming.value = intent
    }

    /** Pressing home slides Sophia into Picture-in-Picture so music keeps playing. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        enterPictureInPictureMode()
    }
}
