package com.orbita.app.ui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbita.app.update.AppRelease
import com.orbita.app.update.AppUpdater
import com.orbita.app.update.UpdateCheck
import kotlinx.coroutines.launch

/** Estado de las actualizaciones automáticas (compartido por el aviso y los Ajustes). */
class Updates {
    var release by mutableStateOf<AppRelease?>(null)
    var status by mutableStateOf<String?>(null)
    var progress by mutableStateOf<Float?>(null)
    var dismissed by mutableStateOf(false)
    var checking by mutableStateOf(false)

    suspend fun check(silent: Boolean) {
        checking = true
        when (val r = AppUpdater.check()) {
            is UpdateCheck.Available -> { release = r.release; status = null }
            UpdateCheck.UpToDate -> if (!silent) status = "Ya tienes la última versión"
            is UpdateCheck.Error -> if (!silent) status = r.message
        }
        checking = false
    }

    suspend fun install(context: Context) {
        val rel = release ?: return
        if (progress != null) return
        try {
            progress = 0f
            val file = AppUpdater.download(context, rel) { progress = it }
            progress = null
            if (!AppUpdater.install(context, file)) {
                status = "Permite instalar apps desde Órbita y vuelve a pulsar Actualizar"
            }
        } catch (e: Exception) {
            progress = null
            status = "La descarga falló: ${e.message ?: "sin conexión"}"
        }
    }
}

@Composable
fun UpdateBanner(updates: Updates, context: Context, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val rel = updates.release
    AnimatedVisibility(
        visible = rel != null && !updates.dismissed,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Space.Panel)
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.size(8.dp).clip(CircleShape).background(Space.Amber))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Nueva órbita disponible", color = Space.Star, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("Versión ${rel?.version ?: ""}", color = Space.Dim, fontSize = 12.sp)
                }
                TextButton(onClick = { scope.launch { updates.install(context) } }) {
                    Text("Actualizar", color = Space.Coral, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { updates.dismissed = true }) {
                    Icon(Icons.Rounded.Close, "Cerrar", tint = Space.Dim)
                }
            }
            updates.progress?.let {
                LinearProgressIndicator(
                    progress = { it },
                    color = Space.Coral,
                    trackColor = Space.PanelHi,
                    modifier = Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 6.dp).height(3.dp),
                )
            }
            updates.status?.let {
                Text(it, color = Space.Dim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp, end = 12.dp))
            }
        }
    }
}
