package com.orbita.app.web

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.orbita.app.data.Network
import com.orbita.app.data.Networks
import com.orbita.app.data.Networks.owns
import java.io.ByteArrayInputStream
import java.io.File

/** Lo que el motor web necesita de la pantalla. */
interface WebHost {
    fun pickFiles(callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams)
}

/**
 * Mantiene una WebView viva por red: cambiar de red es instantáneo y cada una
 * conserva su página, su scroll y su sesión.
 */
class WebPool(private val activity: Activity, private val host: WebHost) {

    private val views = HashMap<String, WebView>()
    private val iconDir = File(activity.filesDir, "icons").apply { mkdirs() }

    /** Favicon de cada red (lo da la propia web la primera vez que se abre). */
    val icons = mutableStateMapOf<String, ImageBitmap>()

    /** Progreso de carga 0..100 por red. */
    val progress = mutableStateMapOf<String, Int>()

    /** Vídeo en pantalla completa (TikTok, Reels…). */
    val fullscreen = mutableStateOf<View?>(null)
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    var blockTrackers = true
    var desktop: Set<String> = emptySet()
    private var mobileUa: String? = null

    init {
        CookieManager.getInstance().setAcceptCookie(true)
        Blocklist.load(activity)
        for (n in Networks.all) {
            val f = File(iconDir, "${n.id}.png")
            if (f.exists()) BitmapFactory.decodeFile(f.path)?.let { icons[n.id] = it.asImageBitmap() }
        }
    }

    fun isOpen(id: String) = views.containsKey(id)

    fun get(net: Network): WebView = views.getOrPut(net.id) { create(net).also { it.loadUrl(net.home) } }

    /** Pausa las redes que no se ven (para que no suene un vídeo escondido) y reanuda la visible. */
    fun focus(id: String) {
        views.forEach { (k, v) -> if (k == id) v.onResume() else v.onPause() }
    }

    fun reload(id: String) = views[id]?.reload()

    /** Chrome de ordenador con la misma versión que el WebView del móvil. */
    private fun desktopUa(mobile: String): String {
        val chrome = Regex("Chrome/[\\d.]+").find(mobile)?.value ?: "Chrome/131.0.0.0"
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) $chrome Safari/537.36"
    }

    fun setDesktop(net: Network, on: Boolean) {
        desktop = if (on) desktop + net.id else desktop - net.id
        val view = views[net.id] ?: return
        val mobile = mobileUa ?: return
        view.settings.userAgentString = if (on) desktopUa(mobile) else mobile
        view.loadUrl(net.home)
    }

    /** Borra cookies y datos guardados de una sola red (cierra su sesión). */
    fun resetNetwork(net: Network) {
        views.remove(net.id)?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.destroy()
        }
        progress.remove(net.id)
        // Solo los dominios propios de la red (no los compartidos, para no cerrar otras sesiones).
        val shared = Networks.all.filter { it.id != net.id }.flatMap { it.hosts }.toSet()
        val own = net.hosts.filter { it !in shared }
        val cm = CookieManager.getInstance()
        for (h in own) {
            for (origin in listOf("https://$h", "https://www.$h", "https://m.$h")) {
                WebStorage.getInstance().deleteOrigin(origin)
                cm.getCookie(origin)?.split(';')?.forEach { c ->
                    val name = c.substringBefore('=').trim()
                    if (name.isNotEmpty()) {
                        cm.setCookie(origin, "$name=; Max-Age=0; Path=/")
                        cm.setCookie(origin, "$name=; Max-Age=0; Path=/; Domain=.$h")
                    }
                }
            }
        }
        cm.flush()
    }

    fun goHome(net: Network) = views[net.id]?.loadUrl(net.home)

    fun canGoBack(id: String) = views[id]?.canGoBack() == true

    fun goBack(id: String) = views[id]?.goBack()

    fun exitFullscreen() = fullscreenCallback?.onCustomViewHidden()

    fun pauseAll() {
        views.values.forEach { it.onPause() }
        views.values.firstOrNull()?.pauseTimers()
        CookieManager.getInstance().flush()
    }

    fun resumeTimers() = views.values.firstOrNull()?.resumeTimers()

    /** Cierra la sesión en todas las redes y borra lo que guardan. */
    fun wipe() {
        views.values.forEach {
            (it.parent as? ViewGroup)?.removeView(it)
            it.clearCache(true)
            it.destroy()
        }
        views.clear()
        progress.clear()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
    }

    fun destroyAll() {
        views.values.forEach { it.destroy() }
        views.clear()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun create(net: Network): WebView = WebView(activity).apply {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        setBackgroundColor(0xFF0C0B1D.toInt())
        isVerticalScrollBarEnabled = false
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = false
            setSupportMultipleWindows(false)
            // Nada sin cifrar dentro de páginas HTTPS, y las webs no pueden leer archivos del móvil.
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            allowFileAccess = false
            allowContentAccess = false
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
            cacheMode = WebSettings.LOAD_DEFAULT
            // Algunas redes bloquean las WebView: nos presentamos como Chrome para móvil.
            val mobile = userAgentString
                .replace("; wv)", ")")
                .replace(Regex("Version/\\d+\\.\\d+ "), "")
            mobileUa = mobile
            userAgentString = if (net.id in desktop) desktopUa(mobile) else mobile
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame) return false
                return route(view, net, request.url, request.hasGesture() || request.isRedirect)
            }

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                val host = request.url.host
                // Nunca se bloquea el contenido de la propia red; sí los anuncios de terceros.
                if (blockTrackers && !request.isForMainFrame && !net.owns(host) && Blocklist.blocks(host)) {
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }
                return null
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                this@WebPool.progress[net.id] = 5
            }

            override fun onPageCommitVisible(view: WebView, url: String?) {
                inject(view)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                inject(view)
                this@WebPool.progress[net.id] = 100
                CookieManager.getInstance().flush()
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                this@WebPool.progress[net.id] = newProgress
            }

            override fun onReceivedIcon(view: WebView, icon: Bitmap?) {
                if (icon == null || icon.width < 16) return
                icons[net.id] = icon.asImageBitmap()
                runCatching {
                    File(iconDir, "${net.id}.png").outputStream().use {
                        icon.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
            }

            override fun onShowFileChooser(
                webView: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams,
            ): Boolean {
                host.pickFiles(filePathCallback, fileChooserParams)
                return true
            }

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                fullscreenCallback?.onCustomViewHidden()
                fullscreen.value = view
                fullscreenCallback = callback
            }

            override fun onHideCustomView() {
                fullscreen.value = null
                fullscreenCallback = null
            }

            override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?) = false
        }

        setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            download(url, userAgent, contentDisposition, mimeType)
        }
    }

    private fun inject(view: WebView) {
        view.evaluateJavascript(NoAppNag.SCRIPT, null)
        if (blockTrackers) view.evaluateJavascript(AdHide.SCRIPT, null)
    }

    /** Decide si un enlace se queda en la red o sale al navegador. Devuelve true si lo gestionamos nosotros. */
    private fun route(view: WebView, net: Network, uri: Uri, byUser: Boolean): Boolean {
        val scheme = uri.scheme?.lowercase()
        // Saltos a la Play Store o a "abre la app": bloqueados siempre.
        if (NoAppNag.isStoreLink(uri)) return true
        if (scheme == "http" || scheme == "https") {
            if (net.owns(uri.host)) {
                // Las redes siempre por HTTPS: si algo pide HTTP, se sube a HTTPS.
                if (scheme == "http") {
                    view.loadUrl(uri.buildUpon().scheme("https").build().toString())
                    return true
                }
                return false
            }
            // Enlace externo: al navegador, pero solo si lo has tocado tú
            // (una web no puede sacarte de Órbita por su cuenta).
            if (byUser) openExternal(uri)
            return true
        }
        if (scheme == "intent") {
            // Las webs piden abrir su app nativa; usamos la dirección web de reserva si la hay.
            val fallback = runCatching {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url")
            }.getOrNull()
            if (fallback != null) {
                val f = Uri.parse(fallback)
                if (net.owns(f.host)) view.loadUrl(fallback)
                else if (byUser && !NoAppNag.isStoreLink(f)) openExternal(f)
            }
            return true
        }
        if (scheme == "mailto" || scheme == "tel" || scheme == "sms") {
            openExternal(uri)
            return true
        }
        // instagram://, twitter://… se ignoran: queremos quedarnos en Órbita.
        return true
    }

    private fun openExternal(uri: Uri) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, "No hay ninguna app para abrir este enlace", Toast.LENGTH_SHORT).show()
        }
    }

    private fun download(url: String, userAgent: String?, disposition: String?, mime: String?) {
        if (!url.startsWith("http")) {
            Toast.makeText(activity, "Esta red no permite descargar este archivo", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val name = URLUtil.guessFileName(url, disposition, mime)
            val req = DownloadManager.Request(Uri.parse(url))
                .setMimeType(mime)
                .addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url) ?: "")
                .addRequestHeader("User-Agent", userAgent ?: "")
                .setTitle(name)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
            (activity.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
            Toast.makeText(activity, "Descargando $name", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(activity, "No se pudo descargar", Toast.LENGTH_SHORT).show()
        }
    }
}

/**
 * Bloqueo de anuncios y rastreadores por dominio: una lista base y las listas públicas
 * (StevenBlack, AdGuard, EasyList España) que se meten en la app al compilar.
 */
object Blocklist {
    private val builtin = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "google-analytics.com",
        "googletagmanager.com", "googletagservices.com", "adservice.google.com", "pagead2.googlesyndication.com",
        "ads-twitter.com", "ads-api.twitter.com", "static.ads-twitter.com",
        "analytics.tiktok.com", "ads.tiktok.com", "business-api.tiktok.com",
        "connect.facebook.net", "an.facebook.com",
        "alb.reddit.com", "events.redditmedia.com", "events.reddit.com",
        "scorecardresearch.com", "criteo.com", "criteo.net", "taboola.com", "outbrain.com",
        "amazon-adsystem.com", "adnxs.com", "hotjar.com", "branch.io", "app-measurement.com",
        "seedtag.com", "teads.tv", "smartadserver.com", "rubiconproject.com", "pubmatic.com",
        "openx.net", "casalemedia.com", "adform.net", "yieldlove.com", "richaudience.com",
    )

    @Volatile
    private var big: Set<String> = emptySet()

    fun load(context: Context) {
        Thread {
            runCatching {
                val set = HashSet<String>(200_000)
                context.assets.open("adhosts.txt").bufferedReader().useLines { lines ->
                    lines.forEach { if (it.isNotBlank()) set.add(it.trim()) }
                }
                big = set
            }
        }.apply { isDaemon = true; name = "orbita-blocklist" }.start()
    }

    fun blocks(host: String?): Boolean {
        var h = host?.lowercase() ?: return false
        val list = big
        while (true) {
            if (h in builtin || h in list) return true
            val dot = h.indexOf('.')
            if (dot < 0 || h.indexOf('.', dot + 1) < 0) return false
            h = h.substring(dot + 1)
        }
    }
}
