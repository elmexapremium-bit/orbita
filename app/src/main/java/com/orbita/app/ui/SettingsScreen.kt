package com.orbita.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbita.app.BuildConfig
import com.orbita.app.MainActivity
import com.orbita.app.data.Networks
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(a: MainActivity, updates: Updates, onWiped: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var block by remember { mutableStateOf(a.prefs.blockTrackers) }
    var confirmWipe by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Space.Deep)
            .windowInsetsPadding(WindowInsets.systemBars)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver", tint = Space.Star)
            }
            Text("Ajustes", color = Space.Star, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        Section("Tus redes", "El orden es el de la rueda, empezando arriba")
        Panel {
            a.order.forEachIndexed { index, id ->
                val net = Networks.byId(id) ?: return@forEachIndexed
                val shown = id !in a.hidden
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Box(Modifier.size(38.dp)) { NetBadge(net, a.pool.icons[id], 38.dp) }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        net.name,
                        color = if (shown) Space.Star else Space.Dim,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        if (index > 0) {
                            a.order.add(index - 1, a.order.removeAt(index)); a.saveOrder()
                        }
                    }, enabled = index > 0) {
                        Icon(Icons.Rounded.KeyboardArrowUp, "Subir", tint = if (index > 0) Space.Dim else Space.PanelHi)
                    }
                    IconButton(onClick = {
                        if (index < a.order.lastIndex) {
                            a.order.add(index + 1, a.order.removeAt(index)); a.saveOrder()
                        }
                    }, enabled = index < a.order.lastIndex) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown, "Bajar",
                            tint = if (index < a.order.lastIndex) Space.Dim else Space.PanelHi,
                        )
                    }
                    Switch(
                        checked = shown,
                        onCheckedChange = { on ->
                            if (on) a.hidden.remove(id)
                            else if (a.visible().size > 1) a.hidden.add(id)
                            a.saveOrder()
                        },
                        colors = orbitSwitch(),
                    )
                }
            }
        }

        Section("Privacidad", null)
        Panel {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Bloquear rastreadores", color = Space.Star, fontSize = 16.sp)
                    Text(
                        "Corta anuncios y analítica de terceros. Los posts patrocinados de cada red siguen apareciendo.",
                        color = Space.Dim, fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = block,
                    onCheckedChange = { block = it; a.prefs.blockTrackers = it; a.pool.blockTrackers = it },
                    colors = orbitSwitch(),
                )
            }
            TextButton(onClick = { confirmWipe = true }, modifier = Modifier.padding(horizontal = 6.dp)) {
                Text("Cerrar sesión en todas las redes", color = Space.Coral)
            }
        }

        Section("Actualizaciones", null)
        Panel {
            Column(Modifier.padding(16.dp)) {
                Text("Órbita ${BuildConfig.VERSION_NAME}", color = Space.Star, fontSize = 16.sp)
                updates.release?.let {
                    Text("Disponible la ${it.version}", color = Space.Amber, fontSize = 13.sp)
                }
                updates.status?.let { Text(it, color = Space.Dim, fontSize = 13.sp) }
                updates.progress?.let {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { it }, color = Space.Coral, trackColor = Space.PanelHi,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (updates.release != null) {
                        TextButton(onClick = { scope.launch { updates.install(context) } }) {
                            Text("Descargar e instalar", color = Space.Coral, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        TextButton(
                            onClick = { scope.launch { updates.check(silent = false) } },
                            enabled = !updates.checking,
                        ) {
                            Text(if (updates.checking) "Buscando…" else "Buscar actualizaciones", color = Space.Violet)
                        }
                    }
                }
            }
        }

        Text(
            "Sin publicidad propia, sin cuentas y sin rastreo. Tus sesiones se guardan solo en este móvil.",
            color = Space.Dim,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
        )
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            containerColor = Space.Panel,
            title = { Text("¿Cerrar todas las sesiones?") },
            text = { Text("Saldrás de todas las redes y se borrarán sus datos guardados en Órbita.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmWipe = false
                    a.pool.wipe()
                    onWiped()
                }) { Text("Cerrar sesiones", color = Space.Coral) }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipe = false }) { Text("Cancelar", color = Space.Dim) }
            },
        )
    }
}

@Composable
private fun Section(title: String, sub: String?) {
    Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 8.dp)) {
        Text(title.uppercase(), color = Space.Violet, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        if (sub != null) Text(sub, color = Space.Dim, fontSize = 12.sp)
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Space.Panel)
            .padding(vertical = 4.dp),
    ) { content() }
}

@Composable
private fun orbitSwitch() = SwitchDefaults.colors(
    checkedThumbColor = Space.Star,
    checkedTrackColor = Space.Violet,
    uncheckedThumbColor = Space.Dim,
    uncheckedTrackColor = Space.PanelHi,
    uncheckedBorderColor = Space.PanelHi,
)
