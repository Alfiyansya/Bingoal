package id.alfiansyah.bingoal.ui

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import id.alfiansyah.bingoal.Appearance

/**
 * Dark status and navigation bar icons on the light look, light ones on the dark look. Applied
 * again when the phone's own setting changes, which resets the bars even when the app forces a look.
 */
@Composable
actual fun SystemBars(appearance: Appearance, dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    LaunchedEffect(dark, isSystemInDarkTheme()) {
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        activity.enableEdgeToEdge(style, style)
    }
}
