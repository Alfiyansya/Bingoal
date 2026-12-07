package id.alfiansyah.bingoal.ui

import androidx.compose.ui.window.ComposeUIViewController
import id.alfiansyah.bingoal.Env
import platform.Foundation.NSBundle
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIViewController

fun MainViewController(objectFinder: ObjectFinder): UIViewController {
    // BINGOAL_ENV in Config.xcconfig: dev for Debug, prod for Release.
    val env = Env.valueOf((NSBundle.mainBundle.objectForInfoDictionaryKey("BingoalEnv") as String).uppercase())
    id.alfiansyah.bingoal.ui.objectFinder = objectFinder
    return ComposeUIViewController {
        App(dataDir = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).first() as String, env = env)
    }
}
