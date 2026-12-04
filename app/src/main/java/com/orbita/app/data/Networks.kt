package com.orbita.app.data

/**
 * Una red social: se abre su versión web móvil dentro de la app.
 * [hosts] son los dominios que se quedan dentro de Órbita; los enlaces a otros sitios
 * se abren en el navegador del móvil.
 */
data class Network(
    val id: String,
    val name: String,
    val home: String,
    val color: Long,
    val mono: String,
    val hosts: List<String>,
    /** Abrir por defecto la versión de ordenador (TikTok móvil corta tras pocos vídeos). */
    val desktopByDefault: Boolean = false,
)

object Networks {
    // Inicios de sesión que algunas redes abren en su propia página.
    private val auth = listOf("accounts.google.com", "appleid.apple.com")

    val all = listOf(
        Network(
            "instagram", "Instagram", "https://www.instagram.com/", 0xFFD6336CL, "Ig",
            listOf("instagram.com", "facebook.com", "fb.com") + auth,
        ),
        Network(
            "tiktok", "TikTok", "https://www.tiktok.com/", 0xFF1C1C24L, "Tt",
            listOf("tiktok.com", "tiktokv.com") + auth,
            desktopByDefault = true,
        ),
        Network(
            "x", "X", "https://x.com/home", 0xFF26262EL, "X",
            listOf("x.com", "twitter.com", "t.co") + auth,
        ),
        Network(
            "facebook", "Facebook", "https://m.facebook.com/", 0xFF1F5FD6L, "Fb",
            listOf("facebook.com", "fb.com", "fb.watch", "messenger.com") + auth,
        ),
        Network(
            "reddit", "Reddit", "https://www.reddit.com/", 0xFFE5501BL, "Rd",
            listOf("reddit.com", "redd.it") + auth,
        ),
        Network(
            "threads", "Threads", "https://www.threads.net/", 0xFF33333DL, "Th",
            listOf("threads.net", "threads.com", "instagram.com") + auth,
        ),
        Network(
            "bluesky", "Bluesky", "https://bsky.app/", 0xFF1A7BEAL, "Bs",
            listOf("bsky.app", "bsky.social") + auth,
        ),
        Network(
            "eol", "EOL", "https://www.elotrolado.net/", 0xFF2E8B7AL, "EOL",
            listOf("elotrolado.net"),
        ),
    )

    fun byId(id: String?): Network? = all.firstOrNull { it.id == id }

    /** ¿Este host pertenece a la red (dominio o subdominio)? */
    fun Network.owns(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return hosts.any { h == it || h.endsWith(".$it") }
    }
}
