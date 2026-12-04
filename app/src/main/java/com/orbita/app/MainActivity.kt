package com.orbita.app

import android.content.ActivityNotFoundException
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.orbita.app.data.Networks
import com.orbita.app.data.Prefs
import com.orbita.app.ui.OrbitaScreen
import com.orbita.app.ui.OrbitaTheme
import com.orbita.app.web.WebHost
import com.orbita.app.web.WebPool

class MainActivity : ComponentActivity(), WebHost {

    lateinit var prefs: Prefs
    lateinit var pool: WebPool

    /** Orden y visibilidad de las redes (se edita en Ajustes). */
    val order = mutableStateListOf<String>()
    val hidden = mutableStateListOf<String>()
    val desktop = mutableStateListOf<String>()
    var current by mutableStateOf("instagram")

    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private val filePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res.resultCode, res.data))
        fileCallback = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        pool = WebPool(this, this).also {
            it.blockTrackers = prefs.blockTrackers
            it.desktop = prefs.desktop
        }
        desktop.addAll(prefs.desktop)
        // TikTok móvil guarda un bloqueo tras pocos vídeos: se limpia una vez al actualizar.
        if (prefs.once("tiktok_reset_1")) Networks.byId("tiktok")?.let { pool.resetNetwork(it) }
        order.addAll(prefs.order)
        hidden.addAll(prefs.hidden)
        current = prefs.last?.takeIf { it in visible() } ?: visible().firstOrNull() ?: Networks.all.first().id

        setContent {
            OrbitaTheme {
                OrbitaScreen(this)
            }
        }
    }

    fun visible(): List<String> = order.filter { it !in hidden }

    fun select(id: String) {
        current = id
        prefs.last = id
    }

    fun saveOrder() {
        prefs.order = order.toList()
        prefs.hidden = hidden.toSet()
        if (current !in visible()) visible().firstOrNull()?.let { select(it) }
    }

    fun setDesktop(id: String, on: Boolean) {
        val net = Networks.byId(id) ?: return
        if (on) { if (id !in desktop) desktop.add(id) } else desktop.remove(id)
        prefs.desktop = desktop.toSet()
        pool.setDesktop(net, on)
    }

    fun setFullscreen(on: Boolean) {
        val ctl = WindowCompat.getInsetsController(window, window.decorView)
        if (on) {
            ctl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctl.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            ctl.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun pickFiles(callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams) {
        fileCallback?.onReceiveValue(null)
        fileCallback = callback
        try {
            filePicker.launch(params.createIntent())
        } catch (_: ActivityNotFoundException) {
            fileCallback?.onReceiveValue(null)
            fileCallback = null
        }
    }

    override fun onStart() {
        super.onStart()
        pool.resumeTimers()
        pool.focus(current)
    }

    override fun onStop() {
        pool.pauseAll()
        super.onStop()
    }

    override fun onDestroy() {
        pool.destroyAll()
        super.onDestroy()
    }
}
