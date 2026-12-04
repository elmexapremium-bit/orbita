# Órbita

Todas tus redes sociales en una sola app Android, sin ir cambiando de app.

- Instagram, TikTok, X, Facebook, Reddit, Threads, Bluesky y el foro EOL (ElOtroLado), cada una con su sesión guardada.
- Un orbe flotante (arrástralo a cualquier borde): tócalo y las redes salen en una rueda a su alrededor.
- Mantén pulsado el orbe para recargar; con la rueda abierta, para volver al inicio de la red.
- Cada red se queda abierta donde la dejaste; los enlaces externos se abren en tu navegador.
- Bloqueo de rastreadores de terceros, subida de fotos, descargas y vídeo a pantalla completa.
- Ajustes: ordenar y ocultar redes, cerrar todas las sesiones, actualizaciones automáticas desde GitHub.

Sin anuncios propios, sin Firebase, sin Play Services, sin cuentas.

## Compilar

Cada push a `main` compila el APK con GitHub Actions y, si están los secretos de firma
(`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), lo publica como versión
para que la app se actualice sola.
