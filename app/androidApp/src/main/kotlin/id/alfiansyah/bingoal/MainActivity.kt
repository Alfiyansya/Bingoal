package id.alfiansyah.bingoal

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.chuckerteam.chucker.api.ChuckerInterceptor
import id.alfiansyah.bingoal.ui.App
import io.ktor.client.engine.okhttp.OkHttp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge() // follows the phone until the app applies the chosen look (SystemBars)
        super.onCreate(savedInstanceState)
        val env = Env.valueOf(BuildConfig.FLAVOR.uppercase())
        // Chucker records the traffic in debug builds; release builds link its no-op twin.
        val engine = OkHttp.create { addInterceptor(ChuckerInterceptor.Builder(applicationContext).build()) }
        setContent { App(dataDir = filesDir.path, env = env, engine = engine) }
    }
}
