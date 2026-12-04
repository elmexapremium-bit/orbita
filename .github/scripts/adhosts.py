"""Descarga listas públicas de anuncios y rastreadores y las junta en un fichero de dominios."""
import re
import sys
import urllib.request

LISTS = [
    "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
    "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt",
    "https://easylist-downloads.adblockplus.org/easylistspanish.txt",
    "https://easylist.to/easylist/easylist.txt",
]

# Dominios que nunca se bloquean: son el contenido de las propias redes.
PROTECTED = [
    "instagram.com", "cdninstagram.com", "facebook.com", "fbcdn.net", "fb.com", "messenger.com",
    "tiktok.com", "tiktokcdn.com", "tiktokcdn-us.com", "tiktokv.com", "ttwstatic.com", "byteoversea.com",
    "x.com", "twitter.com", "twimg.com", "t.co", "reddit.com", "redditstatic.com", "redditmedia.com",
    "redd.it", "threads.net", "threads.com", "bsky.app", "bsky.social", "bsky.network",
    "elotrolado.net", "google.com", "gstatic.com", "googleapis.com", "apple.com", "github.com",
    "githubusercontent.com",
]

DOMAIN = re.compile(r"^[a-z0-9-]+(\.[a-z0-9-]+)+$")


def fetch(url):
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "Orbita-build"})
        with urllib.request.urlopen(req, timeout=60) as r:
            return r.read().decode("utf-8", "ignore").splitlines()
    except Exception as e:  # una lista caída no debe romper la compilación
        print(f"::warning::No se pudo descargar {url}: {e}")
        return []


def abp_domain(rule):
    # ||dominio^  o  ||dominio^$third-party  (sin rutas ni restricciones por sitio)
    if not rule.startswith("||"):
        return None
    body = rule[2:]
    if "^" not in body:
        return None
    dom, rest = body.split("^", 1)
    if rest and not rest.startswith("$"):
        return None
    if "domain=" in rest or "badfilter" in rest or "important" in rest and "domain" in rest:
        return None
    return dom


blocked, allowed = set(), set()
for url in LISTS:
    for line in fetch(url):
        line = line.strip().lower()
        if not line or line[0] in "#!":
            continue
        if line.startswith("@@"):
            d = abp_domain(line[2:])
            if d:
                allowed.add(d)
            continue
        if line.startswith(("0.0.0.0 ", "127.0.0.1 ")):
            parts = line.split()
            d = parts[1] if len(parts) > 1 else None
        else:
            d = abp_domain(line)
        if d and DOMAIN.match(d) and d not in ("localhost", "0.0.0.0"):
            blocked.add(d)

def protected(d):
    return any(d == p or p.endswith("." + d) for p in PROTECTED)

final = sorted(d for d in blocked - allowed if not protected(d))
with open(sys.argv[1], "w") as f:
    f.write("\n".join(final))
print(f"Bloqueo de anuncios: {len(final)} dominios")
