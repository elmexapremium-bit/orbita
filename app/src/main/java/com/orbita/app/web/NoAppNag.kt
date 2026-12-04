package com.orbita.app.web

import android.net.Uri

/** Evita que las redes te empujen a instalar o abrir su app nativa. */
object NoAppNag {

    // Tiendas y redirectores de "abre la app" que nunca deben abrirse desde Órbita.
    private val storeHosts = listOf(
        "play.google.com", "market.android.com", "apps.apple.com", "itunes.apple.com",
        "onelink.me", "app.link", "app.adjust.com", "adj.st", "smart.link", "appsflyer.com",
        "go.onelink.me", "app.appsflyer.com",
    )

    fun isStoreLink(uri: Uri?): Boolean {
        if (uri == null) return false
        if (uri.scheme.equals("market", ignoreCase = true)) return true
        val h = uri.host?.lowercase() ?: return false
        return storeHosts.any { h == it || h.endsWith(".$it") }
    }

    /**
     * Script que se inyecta en cada página: oculta botones y banners de "Abrir la app"
     * y, si sale una ventana para instalarla, pulsa "Ahora no" por ti.
     */
    const val SCRIPT = """
(function () {
  if (window.__orbitaNoNag) return;
  window.__orbitaNoNag = true;

  var css = document.createElement('style');
  css.textContent =
    'a[href*="play.google.com"],a[href^="intent:"],a[href^="market:"],a[href*="onelink.me"],' +
    'a[href*="app.link"],a[href*="apps.apple.com"],[class*="xpromo"],[id*="xpromo"],' +
    'xpromo-app-selector,xpromo-nsfw-blocking-modal,shreddit-experience-tree{display:none!important}';
  (document.head || document.documentElement).appendChild(css);

  var OPEN = /^(abrir|open|usar|use|descargar|download|get|obtener|instalar|install|ver|see|cambiar a|switch to|continuar|continue)( en| in| la| el| the| en la| en el| in the)? ?(app|apps|aplicaci[oó]n|instagram|tiktok|facebook|reddit|threads|bluesky)$/i;
  var DISMISS = /^(ahora no|not now|no,? gracias|no thanks|quiz[aá]s m[aá]s tarde|maybe later|m[aá]s tarde|later|continuar en (el )?navegador|continue (in|on) (the )?(browser|web)|seguir en (el )?navegador|seguir en la web|stay on (the )?web|cancelar|cancel|cerrar|close)$/i;

  function label(el) {
    var t = (el.innerText || el.textContent || el.getAttribute('aria-label') || '');
    return t.replace(/\s+/g, ' ').trim();
  }

  function floating(el) {
    for (var i = 0, n = el; n && n !== document.body && i < 12; i++, n = n.parentElement) {
      if (n.getAttribute && (n.getAttribute('role') === 'dialog' || n.getAttribute('aria-modal') === 'true')) return n;
      var p = getComputedStyle(n).position;
      if (p === 'fixed' || p === 'sticky') return n;
    }
    return null;
  }

  function handle(el) {
    if (el.__orbita) return;
    el.__orbita = true;
    var box = floating(el);
    if (!box) { el.style.setProperty('display', 'none', 'important'); return; }
    var btns = box.querySelectorAll('button,a,[role=button]');
    for (var i = 0; i < btns.length; i++) {
      if (DISMISS.test(label(btns[i]))) { btns[i].click(); return; }
    }
    // Solo se quita la ventana entera si es una ventana emergente de verdad;
    // si es la propia página (como el visor de TikTok), solo se quita el botón.
    var modal = box.getAttribute('role') === 'dialog' || box.getAttribute('aria-modal') === 'true';
    if (!modal) {
      el.style.setProperty('display', 'none', 'important');
      return;
    }
    box.style.setProperty('display', 'none', 'important');
    document.documentElement.style.overflow = '';
    document.body.style.overflow = '';
  }

  function scan(root) {
    var els = root.querySelectorAll('a,button,[role=button],[role=link]');
    for (var i = 0; i < els.length; i++) {
      var t = label(els[i]);
      if (t.length > 0 && t.length < 40 && OPEN.test(t)) handle(els[i]);
    }
    if (location.hostname.indexOf('reddit') >= 0) {
      var all = root.querySelectorAll('*');
      for (var j = 0; j < all.length; j++) if (all[j].shadowRoot) scan(all[j].shadowRoot);
    }
  }

  var queued = false;
  function later() {
    if (queued) return;
    queued = true;
    setTimeout(function () { queued = false; try { scan(document); } catch (e) {} }, 400);
  }

  later();
  new MutationObserver(later).observe(document.documentElement, { childList: true, subtree: true });
})();
"""
}
