package id.alfiansyah.bingoal.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import id.alfiansyah.bingoal.Appearance
import platform.UIKit.UIApplication
import platform.UIKit.UIUserInterfaceStyle

/**
 * Sets the window's style, so the status bar matches the chosen look. [Appearance.SYSTEM] leaves it
 * unspecified: the window then follows the phone again, and so does isSystemInDarkTheme().
 */
@Composable
actual fun SystemBars(appearance: Appearance, dark: Boolean) {
    LaunchedEffect(appearance) {
        UIApplication.sharedApplication.keyWindow?.overrideUserInterfaceStyle = when (appearance) {
            Appearance.SYSTEM -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
            Appearance.LIGHT -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
            Appearance.DARK -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
        }
    }
}
