package com.orbita.app.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.orbita.app.MainActivity
import com.orbita.app.data.Networks

@Composable
fun OrbitaScreen(a: MainActivity) {
    val pool = a.pool
    val net = Networks.byId(a.current) ?: Networks.all.first()
    var menuOpen by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var generation by remember { mutableIntStateOf(0) }
    var orbRight by remember { mutableStateOf(a.prefs.orbRight) }
    var orbY by remember { mutableStateOf(a.prefs.orbY) }
    val updates = remember { Updates() }
    val video = pool.fullscreen.value

    LaunchedEffect(Unit) { updates.check(silent = true) }
    LaunchedEffect(a.current, generation) { pool.focus(a.current) }
    LaunchedEffect(video != null) { a.setFullscreen(video != null) }

    BackHandler {
        when {
            video != null -> pool.exitFullscreen()
            settings -> settings = false
            menuOpen -> menuOpen = false
            pool.canGoBack(a.current) -> pool.goBack(a.current)
            // Sin cerrar del todo: así las redes siguen abiertas al volver.
            else -> a.moveTaskToBack(true)
        }
    }

    Box(Modifier.fillMaxSize().background(Space.Deep)) {
        // La red visible.
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            key(generation) {
                AndroidView(
                    factory = { FrameLayout(it) },
                    update = { frame ->
                        val web = pool.get(net)
                        if (web.parent !== frame) {
                            (web.parent as? ViewGroup)?.removeView(web)
                            frame.removeAllViews()
                            frame.addView(web)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            LoadBar(pool.progress[net.id] ?: 100)
        }

        OrbitLayer(
            networks = a.visible().mapNotNull { Networks.byId(it) },
            currentId = a.current,
            icons = pool.icons,
            loading = pool.progress[net.id] ?: 100,
            open = menuOpen,
            orbRight = orbRight,
            orbY = orbY,
            onOpenChange = { menuOpen = it },
            onSelect = { id ->
                // Volver a tocar la red en la que ya estás la lleva al inicio.
                if (id == a.current && pool.isOpen(id)) pool.goHome(net)
                a.select(id)
            },
            onReload = {
                pool.reload(a.current)
                Toast.makeText(a, "Recargando ${net.name}", Toast.LENGTH_SHORT).show()
            },
            onHome = { pool.goHome(Networks.byId(a.current) ?: net) },
            onSettings = { settings = true },
            onOrbMoved = { right, y ->
                orbRight = right; orbY = y
                a.prefs.orbRight = right; a.prefs.orbY = y
            },
        )

        AnimatedVisibility(
            visible = settings,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            SettingsScreen(
                a = a,
                updates = updates,
                onWiped = { generation++ },
                onClose = { settings = false },
            )
        }

        UpdateBanner(updates, a)

        // Vídeo a pantalla completa por encima de todo.
        if (video != null) {
            AndroidView(
                factory = { FrameLayout(it).apply { setBackgroundColor(android.graphics.Color.BLACK) } },
                update = { frame ->
                    if (video.parent !== frame) {
                        (video.parent as? ViewGroup)?.removeView(video)
                        frame.removeAllViews()
                        frame.addView(video, FrameLayout.LayoutParams(-1, -1))
                    }
                },
                modifier = Modifier.fillMaxSize().background(Color.Black),
            )
        }
    }
}

@Composable
private fun LoadBar(progress: Int) {
    val shown by animateFloatAsState(if (progress in 1..99) 1f else 0f, label = "barra")
    val p by animateFloatAsState(progress / 100f, label = "avance")
    if (shown > 0.01f) {
        Box(
            Modifier
                .fillMaxWidth(p)
                .height(2.5.dp)
                .graphicsLayer { alpha = shown }
                .background(Space.bar),
        )
    }
}
