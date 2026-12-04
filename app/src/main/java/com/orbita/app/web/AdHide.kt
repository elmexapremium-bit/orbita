package com.orbita.app.web

/**
 * Bloqueo visual: esconde los huecos y contenedores de anuncios que quedan en la página
 * (aunque el anuncio ya no cargue, a veces dejan un cuadro enorme vacío).
 */
object AdHide {
    const val SCRIPT = """
(function () {
  if (window.__orbitaAds) return;
  window.__orbitaAds = true;

  var css = document.createElement('style');
  css.textContent = [
    'ins.adsbygoogle', '.adsbygoogle', 'amp-ad', 'amp-embed', 'amp-sticky-ad',
    '[id^="google_ads_"]', '[id^="div-gpt-ad"]', '[id*="gpt-ad"]', '[id*="gpt_ad"]',
    'iframe[id^="google_ads_iframe"]', '[data-google-query-id]', '[data-ad-slot]', '[data-adunit]',
    '[data-ad-unit]', '[data-ad]', '[data-ads]', '[data-adzone]',
    'iframe[src*="doubleclick"]', 'iframe[src*="googlesyndication"]', 'iframe[src*="adnxs"]',
    'iframe[src*="smartadserver"]', 'iframe[src*="seedtag"]', 'iframe[src*="teads"]',
    '[id*="taboola"]', '[class*="taboola"]', '[id*="outbrain"]', '[class*="outbrain"]', '.OUTBRAIN',
    '[class*="seedtag"]', '[id*="seedtag"]', '.teads-inread', '[class*="teads"]',
    '.ad-slot', '.adslot', '.ad-banner', '.banner-ad', '.ad-container', '.ad-wrapper', '.ad-unit',
    '.advertisement', '.advertising', '.publicidad', '.sticky-ad', '.ad-sticky', '.adsense',
    '[id^="ad-slot"]', '[id^="adslot"]', '[id^="banner-ad"]', '[id^="publicidad"]', '[id^="advertisement"]',
    '[class*="interstitial"]', '[id*="interstitial"]',
    '[aria-label="Publicidad"]', '[aria-label="Advertisement"]', '[aria-label="Anuncio"]'
  ].join(',') + '{display:none!important;height:0!important;min-height:0!important}';
  (document.head || document.documentElement).appendChild(css);

  var LABEL = /^(publicidad|advertisement|advertising|anuncio|anuncios|sponsored|patrocinado)$/i;
  // En las redes sociales "Anuncio" está dentro de los posts: ahí no se toca la página.
  var social = /(^|\.)(instagram|facebook|tiktok|x|twitter|reddit|threads|bsky)\.(com|net|app)$/.test(location.hostname);

  function hideLabelled() {
    if (social) return;
    var els = document.querySelectorAll('div,span,p,small,strong,h2,h3,h4,h5,h6');
    for (var i = 0; i < els.length; i++) {
      var el = els[i];
      if (el.__orbitaAd || el.children.length > 2) continue;
      var t = (el.textContent || '').replace(/\s+/g, ' ').trim();
      if (!LABEL.test(t)) continue;
      el.__orbitaAd = true;
      // Se quita la etiqueta "PUBLICIDAD" y el bloque que la contiene (el hueco del anuncio).
      var box = el.parentElement;
      if (box && box !== document.body && box.getBoundingClientRect().height < innerHeight * 1.5) {
        box.style.setProperty('display', 'none', 'important');
      } else {
        el.style.setProperty('display', 'none', 'important');
      }
    }
  }

  function freeScroll() {
    // Anuncios a pantalla completa que bloquean el desplazamiento.
    var fixed = document.querySelectorAll('body > div, body > iframe');
    for (var i = 0; i < fixed.length; i++) {
      var f = fixed[i];
      var st = getComputedStyle(f);
      if (st.position !== 'fixed' || f.__orbitaAd) continue;
      var r = f.getBoundingClientRect();
      var hasAdFrame = f.tagName === 'IFRAME' || f.querySelector('iframe:not([src*="' + location.hostname + '"])');
      if (hasAdFrame && r.width >= innerWidth * 0.9 && r.height >= innerHeight * 0.6 && parseInt(st.zIndex || '0') > 1000) {
        f.__orbitaAd = true;
        f.style.setProperty('display', 'none', 'important');
        document.documentElement.style.overflow = '';
        document.body.style.overflow = '';
      }
    }
  }

  var queued = false;
  function later() {
    if (queued) return;
    queued = true;
    setTimeout(function () {
      queued = false;
      try { hideLabelled(); freeScroll(); } catch (e) {}
    }, 500);
  }

  later();
  new MutationObserver(later).observe(document.documentElement, { childList: true, subtree: true });
})();
"""
}
