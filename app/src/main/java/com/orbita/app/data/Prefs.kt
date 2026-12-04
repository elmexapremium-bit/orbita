package com.orbita.app.data

import android.content.Context

/** Ajustes guardados: orden de las redes, cuáles se ven, la última abierta y dónde está el orbe. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("orbita", Context.MODE_PRIVATE)

    /** Ids de todas las redes en el orden elegido (las nuevas se añaden al final). */
    var order: List<String>
        get() {
            val saved = sp.getString("order", null)?.split(',')?.filter { Networks.byId(it) != null }
                ?: emptyList()
            return saved + Networks.all.map { it.id }.filter { it !in saved }
        }
        set(v) = sp.edit().putString("order", v.joinToString(",")).apply()

    var hidden: Set<String>
        get() = sp.getStringSet("hidden", emptySet())!!.toSet()
        set(v) = sp.edit().putStringSet("hidden", v).apply()

    var last: String?
        get() = sp.getString("last", null)
        set(v) = sp.edit().putString("last", v).apply()

    /** Lado del orbe: true = derecha. */
    var orbRight: Boolean
        get() = sp.getBoolean("orbRight", true)
        set(v) = sp.edit().putBoolean("orbRight", v).apply()

    /** Altura del orbe como fracción de la pantalla (0 arriba, 1 abajo). */
    var orbY: Float
        get() = sp.getFloat("orbY", 0.78f)
        set(v) = sp.edit().putFloat("orbY", v).apply()

    /** Redes que se abren en versión de ordenador. */
    var desktop: Set<String>
        get() = sp.getStringSet("desktop", null)?.toSet()
            ?: Networks.all.filter { it.desktopByDefault }.map { it.id }.toSet()
        set(v) = sp.edit().putStringSet("desktop", v).apply()

    /** Tareas de limpieza que se hacen una sola vez tras actualizar. */
    fun once(key: String): Boolean {
        if (sp.getBoolean("once_$key", false)) return false
        sp.edit().putBoolean("once_$key", true).apply()
        return true
    }

    var blockTrackers: Boolean
        get() = sp.getBoolean("blockTrackers", true)
        set(v) = sp.edit().putBoolean("blockTrackers", v).apply()
}
