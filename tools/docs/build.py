"""Builds the READMEs, the language buttons, the guide and the texts of the website.

The texts live in lang/<code>.json, one file per language. {Words in braces} are labels of the app
and come from its own translations, so the documents always name a button as the app does.

    python tools/docs/build.py          write everything
    python tools/docs/build.py --check  fail if a text is missing or a file is out of date
"""
import html
import json
import re
import sys
from pathlib import Path
from urllib.parse import quote

from pages import access_rows, pages, rich

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
REPO = "https://github.com/kevxngg/monitor-root"
SITE = "https://kevxngg.github.io/monitor-root/"
APK = REPO + "/releases/latest/download/MonitorRoot.apk"
TELEGRAM = "https://t.me/monitorroot"
NAMES = {
    "en": ("English", "English"), "es": ("Español", "Spanish"), "pt": ("Português", "Portuguese"),
    "fr": ("Français", "French"), "de": ("Deutsch", "German"), "it": ("Italiano", "Italian"),
    "pl": ("Polski", "Polish"), "tr": ("Türkçe", "Turkish"), "vi": ("Tiếng Việt", "Vietnamese"),
    "id": ("Bahasa Indonesia", "Indonesian"), "ru": ("Русский", "Russian"), "uk": ("Українська", "Ukrainian"),
    "ar": ("العربية", "Arabic"), "hi": ("हिन्दी", "Hindi"), "zh": ("中文", "Chinese"),
    "ja": ("日本語", "Japanese"), "ko": ("한국어", "Korean"),
}
# Width of each name at 12.5 px, measured once: SVG text cannot measure itself
WIDTHS = {
    "en": 41, "es": 44, "pt": 58, "fr": 46, "de": 46, "it": 42, "pl": 33, "tr": 38, "vi": 57, "id": 98,
    "ru": 47, "uk": 64, "ar": 50, "hi": 29, "zh": 25, "ja": 38, "ko": 38,
}
FEATURES = ["1", "2", "_hist", "_net", "_rules", "3", "4", "5", "6", "7", "8", "9", "10", "11", "_look"]
# Texts the home page needs: the ones marked in it plus those main.js and i18n.js ask for
RUNTIME = ["title", "lang_label", "v_latest", "v_ver", "d_none", "d_search", "a_pause", "a_resume", "a_disk", "a_apps", "a_android"]
# Words of the app used by the demo and the menus of the website, taken from its translations
APP = {
    "a_proc": "Procesos", "a_perf": "Rendimiento", "a_net": "Red", "a_mem": "Memoria", "a_disk": "Disco", "a_name": "Nombre",
    "a_down": "Descarga", "a_up": "Subida", "a_today": "Hoy", "a_apps": "Aplicaciones", "a_android": "Procesos de Android",
    "a_pause": "Pausar", "a_resume": "Reanudar", "a_cont": "Gráficos continuos", "a_accent": "Color de acento",
    "a_theme": "Tema de la aplicación", "a_on": "Activado", "a_off": "Desactivado", "a_top": "Más activas en ese momento",
    "a_slide": "Desliza el dedo por el gráfico", "a_temp": "Temperatura", "a_batt": "Batería", "a_close": "Cerrar", "a_menu": "Menú",
    "a_24": "24 horas", "a_project": "Proyecto", "a_live": "En vivo", "a_basic": "Básico", "a_open": "Abrir", "a_settings": "Configuración",
}
THEMES = ["Medianoche", "Nord", "Drácula", "Bosque", "Café", "Gruvbox", "Solarized oscuro", "Alto contraste", "Solarized claro", "Papel", "Lavanda", "Menta"]
ACCENTS = ["Azul", "Turquesa", "Verde", "Lima", "Ámbar", "Naranja", "Rojo", "Rosa", "Morado", "Gris"]
APP |= {f"a_t{i}": n for i, n in enumerate(THEMES)} | {f"a_c{i}": n for i, n in enumerate(ACCENTS)}
VERSION = "?v=12"


def load():
    rows = [l.split("\t") for l in (ROOT / "app/src/main/assets/i18n.tsv").read_text("utf-8").splitlines() if l]
    cols, terms = rows[0], {r[0]: r for r in rows}
    texts = {}
    for code in NAMES:
        raw = json.loads((HERE / f"lang/{code}.json").read_text("utf-8"))
        i = cols.index(code)
        # {v} is filled in the page with the version
        texts[code] = {k: re.sub(r"\{([^{}]{2,})\}", lambda m: terms[m[1]][i], v) for k, v in raw.items()}
        texts[code] |= {k: terms[v][i] for k, v in APP.items()}
    want = set(texts["en"])
    for code, t in texts.items():
        if set(t) != want or not all(v.strip() for v in t.values()):
            sys.exit(f"{code}: missing or extra texts {sorted(want ^ set(t))}")
    return texts, {code: {k: r[cols.index(code)] for k, r in terms.items()} for code in NAMES}


# ---------- Language buttons ----------

def button(code, active, dark):
    name, w = NAMES[code][0], WIDTHS[code]
    total = w + 50
    ink, sub, fill, line = (
        ("#F0F4FA", "#8FC1FF", "#17283F", "#4C9DFF") if active and dark else
        ("#0B2A52", "#1767C9", "#E6F0FF", "#4C9DFF") if active else
        ("#C6CDD8", "#8A94A3", "#1B1F26", "#343B46") if dark else
        ("#3A424E", "#6A7482", "#F6F8FA", "#D0D7DE"))
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{total}" height="32" viewBox="0 0 {total} 32" role="img" aria-label="{name}">'
        f'<title>{name}</title><rect x=".5" y=".5" width="{total - 1}" height="31" rx="8" fill="{fill}" stroke="{line}"/>'
        f'<g font-family="\'Segoe UI\',system-ui,-apple-system,\'Noto Sans\',\'Noto Sans CJK SC\',sans-serif" font-weight="600">'
        f'<text x="11" y="20" font-size="10" letter-spacing=".4" fill="{sub}">{code.upper()}</text>'
        f'<path d="M31.5 10v12" stroke="{line}"/>'
        f'<text x="40" y="20.4" font-size="12.5" fill="{ink}" textLength="{w}" lengthAdjust="spacingAndGlyphs">{name}</text></g></svg>\n')


def bar(current):
    up = "" if current == "en" else "../"
    out = ['<p align="center">']
    for i, code in enumerate(NAMES):
        if i in (6, 12):
            out.append("  <br>")
        link = "#monitor-root" if code == current else up + ("README.md" if code == "en" else ("" if up else "readme/") + f"README.{code}.md")
        if up and code != "en" and code != current:
            link = f"README.{code}.md"
        src = f"{up}docs/img/lang/{code}{'-on' if code == current else ''}"
        out.append(f'  <a href="{link}"><picture><source media="(prefers-color-scheme: dark)" srcset="{src}-dark.svg">'
                   f'<img src="{src}.svg" alt="{NAMES[code][0]}" height="32"></picture></a>')
    return "\n".join(out + ["</p>"])


# ---------- READMEs ----------

def guide_url(code):
    return "guide/" + ("" if code == "en" else code + "/")


def readme(code, t, basic):
    up = "" if code == "en" else "../"
    shots = " ".join(
        f'<img src="{up}docs/img/l10n/{code}/{k}.jpg" width="31%" alt="{html.escape(a)}">'
        for k, a in (("processes", t["f1"]), ("memory", t["f2"]), ("history", t["f_hist"]),
                     ("battery", t["n_bat"]), ("games", t["n_game"]), ("settings", t["n_set"])))
    o = [
        '<div align="center">', "", f'<img src="{up}docs/img/logo.svg" width="112" alt="Monitor Root">', "",
        "# Monitor Root", "", f"**{t['hero_tag']}**", "", bar(code), "",
        f"[![{t['v_latest']}](https://img.shields.io/github/v/release/kevxngg/monitor-root?display_name=release&label={quote(t['v_latest'])}&color=4C9DFF)]({REPO}/releases/latest)",
        f"[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-2A2F37)](#{'install' if code == 'en' else 'monitor-root'})",
        f"[![AGPL v3](https://img.shields.io/badge/AGPL-v3-2A2F37)]({up}LICENSE)", "",
        f"**[{t['cta_download']}]({APK})** · [{t['site']}]({SITE}?lang={code}) · [{t['nav_guide']}]({SITE}{guide_url(code)}) · "
        f"[{t['n_all']}]({REPO}/releases) · [{t['a6l']}]({REPO}/issues/new) · [{t['tg_join']}]({TELEGRAM})", "",
        shots, "", "</div>", "",
    ]
    if code == "ar":
        o += ['<div dir="rtl">', ""]
    o += [t["hero_lead"], "", f"## {t['nav_features']}", "", "| | |", "|---|---|"]
    o += [f"| **{t['f' + k]}** | {t['f' + k + ('p' if k[0] != '_' else '_p')]} |" for k in FEATURES]
    o += ["", f"## {t['r_access']}", "", f"| | Root | Shizuku | {basic} |", "|---|:---:|:---:|:---:|"]
    o += ["| " + " | ".join(r) + " |" for r in access_rows(t)]
    o += ["", f"## {t['nav_install']}", "", t["i_intro"], ""]
    o += [f"{i}. **{t[f'i{i}']}.** {t[f'i{i}p']}" for i in range(1, 5)]
    o += ["", f"## {t['nav_guide']}", "", f"[{t['g_intro']}]({SITE}{guide_url(code)})", "", f"## {t['nav_faq']}", ""]
    for i in range(1, 7):
        link = f" [{t['a6l']}]({REPO}/issues/new)" if i == 6 else ""
        o += [f"**{t[f'q{i}']}**<br>", t[f"a{i}"] + link, ""]
    if code == "en":
        o += [(HERE / "README.en.extra.md").read_text("utf-8").strip(), ""]
    o += ["---", "", t["lic"].replace("](LICENSE", f"]({up}LICENSE"), "", t["foot"], ""]
    if code != "en":
        o += [f"[{t['fix_tr']}]({REPO}/issues/new)", ""]
    if code == "ar":
        o += ["</div>", ""]
    return "\n".join(o)


# ---------- Website ----------

def slug_url(code, slug=""):
    return guide_url(code) + (slug + "/" if slug else "")


def icon(up, name):
    return f'<svg aria-hidden="true"><use href="{up}icons.svg#i-{name}"/></svg>'


def docs(code, t, term):
    """Every page of the documentation in one language, and what its search looks through."""
    depth = "../" if code == "en" else "../../"
    groups = pages(code, t, lambda s: term[s], depth + "../")
    flat = [(g, *pg) for g, items in groups for pg in items]
    out, index = {}, []
    for n, (group, slug, ic, title, summary, body) in enumerate(flat):
        out[slug] = doc_page(code, t, depth + "../", groups, slug, title, summary, body, group,
                             flat[n - 1] if n else None, flat[n + 1] if n + 1 < len(flat) else None)
        parts = re.split(r'<h2 id="([\w-]+)">(.*?)</h2>', body)
        plain = lambda x: re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", " ", x))).strip()
        index.append([slug, title, "", "", summary + " " + plain(parts[0])])
        index += [[slug, title, parts[i], plain(parts[i + 1]), plain(parts[i + 2])] for i in range(1, len(parts), 3)]
    cards = "".join(
        f'<h2 id="g{i}">{rich(g)}</h2><div class="cards">' + "".join(
            f'<a class="card" href="{slug}/">{icon(depth, ic)}<b>{rich(title)}</b><span>{rich(short(summary))}</span></a>'
            for slug, ic, title, summary, _ in items) + "</div>" for i, (g, items) in enumerate(groups, 1))
    out[""] = doc_page(code, t, depth, groups, "", t["d_docs"], t["d_about_p"], cards, "", None, flat[0])
    return out, index


def short(s):
    """First sentence of a summary, for the cards."""
    return re.split(r"(?<=[.。।])\s*(?=\S)", s.replace("**", ""), maxsplit=1)[0] if len(s) > 90 else s.replace("**", "")


def doc_page(code, t, up, groups, slug, title, summary, body, group, prev, nxt):
    here = "../" if slug else ""
    nav = "".join(
        f"<li><b>{rich(g)}</b><ul>" + "".join(
            f'<li><a href="{here}{s}/"{" aria-current=page" if s == slug else ""}>{icon(up, ic)}{rich(ti)}</a></li>' for s, ic, ti, *_ in items) + "</ul></li>"
        for g, items in groups)
    langs = "".join(
        f'<li><a href="{up}{slug_url(c, slug)}" lang="{c}" hreflang="{c}"{" aria-current=true" if c == code else ""}>{n}</a></li>' for c, (n, _) in NAMES.items())
    heads = re.findall(r'<h2 id="([\w-]+)">(.*?)</h2>', body)
    toc = f'<b>{t["d_toc"]}</b><ul>' + "".join(f'<li><a href="#{i}">{x}</a></li>' for i, x in heads) + "</ul>" if len(heads) > 1 else ""
    alts = "".join(f'<link rel="alternate" hreflang="{c}" href="{SITE}{slug_url(c, slug)}">\n' for c in NAMES)
    step = lambda x, k, cls: f'<a class="{cls}" href="{here}{x[1]}/"><small>{t[k]}</small><b>{rich(x[3])}</b></a>' if x else "<span></span>"
    full = f"{title} · Monitor Root"
    desc = html.escape(short(summary))
    return f"""<!DOCTYPE html>
<html lang="{code}"{' dir="rtl"' if code == "ar" else ""}>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>{html.escape(full)}</title>
<meta name="description" content="{desc}">
<link rel="canonical" href="{SITE}{slug_url(code, slug)}">
{alts}<link rel="alternate" hreflang="x-default" href="{SITE}{slug_url("en", slug)}">
<meta name="theme-color" content="#0E1013">
<meta property="og:type" content="article">
<meta property="og:title" content="{html.escape(full)}">
<meta property="og:description" content="{desc}">
<meta property="og:image" content="{SITE}img/bg-poster.jpg?v=2">
<link rel="icon" href="{up}img/logo.svg">
<link rel="stylesheet" href="{up}site.css{VERSION}">
<link rel="stylesheet" href="{up}docs.css{VERSION}">
</head>
<body class="docs" data-root="{up}" data-slug="{slug}">
<div class="offer" hidden><span></span><a></a><button type="button" aria-label="{t['a_close']}">✕</button></div>
<header class="dhead">
<button class="dmenu" type="button" aria-expanded="false" aria-controls="dnav" aria-label="{t['a_menu']}">{icon(up, "list")}</button>
<a class="player" href="{up}?lang={code}"><img src="{up}img/logo.svg" width="30" height="30" alt=""><b>Monitor Root</b></a>
<a class="dhead__docs" href="{here or './'}">{t['d_docs']}</a>
<button class="find" type="button" data-find>{icon(up, "find")}<span>{t['d_search']}</span><kbd>Ctrl K</kbd></button>
<details class="glang"><summary>{icon(up, "lang")}<span>{NAMES[code][0]}</span></summary><ul>{langs}</ul></details>
<a class="dhead__gh" href="{REPO}" aria-label="GitHub">{icon(up, "gh")}</a>
<a class="play" href="{APK}">{icon(up, "down")}<span>{t['cta_download']}</span></a>
</header>
<div class="dwrap">
<nav class="dnav" id="dnav" aria-label="{html.escape(t['d_docs'])}"><ul>{nav}</ul></nav>
<main>
{f'<p class="crumb">{rich(group)}</p>' if group else ""}
<h1>{rich(title)}</h1>
<p class="dlead">{rich(summary)}</p>
<div class="prose">{body}</div>
<nav class="steps">{step(prev, "d_prev", "steps__prev")}{step(nxt, "d_next", "steps__next")}</nav>
<footer class="dfoot"><p>{rich(t['lic'])}</p><p>{rich(t['foot'])}</p>{"" if code == "en" else f'<p><a href="{REPO}/issues/new">{t["fix_tr"]}</a></p>'}</footer>
</main>
<aside class="dtoc">{toc}</aside>
</div>
<dialog class="finder" aria-label="{html.escape(t['d_search'])}" data-index="{up}guide/search/{code}.json" data-base="{here or './'}" data-none="{html.escape(t['d_none'])}"><input type="search" placeholder="{html.escape(t['d_search'])}" aria-label="{html.escape(t['d_search'])}" autocomplete="off" spellcheck="false"><ul></ul></dialog>
<script src="{up}gh.js{VERSION}" defer></script>
<script src="{up}search.js{VERSION}" defer></script>
<script src="{up}guide/langs.js{VERSION}" defer></script>
<script src="{up}docs.js{VERSION}" defer></script>
</body>
</html>
"""


def home(page, t):
    """The English text of the home page is written in the page itself, for search engines."""
    page = re.sub(r'(data-i18n="(\w+)"[^>]*>)[^<]*(?=<)', lambda m: m[1] + html.escape(t[m[2]], quote=False), page)
    page = re.sub(r'data-i18n-label="(\w+)"(?: aria-label="[^"]*")?', lambda m: f'data-i18n-label="{m[1]}" aria-label="{html.escape(t[m[1]])}"', page)
    page = re.sub(r"((?:strings|i18n|gh|demo|search|main)\.js|site\.css)\?v=\d+", lambda m: m[1] + VERSION, page)
    return re.sub(r"<title>.*?</title>", f"<title>{t['title']}</title>", page, count=1)


def main():
    (texts, terms), out = load(), {}
    slugs = []
    for code, t in texts.items():
        out["README.md" if code == "en" else f"readme/README.{code}.md"] = readme(code, t, t["a_basic"])
        made, index = docs(code, t, terms[code])
        slugs = list(made)
        for slug, page in made.items():
            out[f"docs/{slug_url(code, slug)}index.html"] = page
        out[f"docs/guide/search/{code}.json"] = json.dumps(index, ensure_ascii=False, separators=(",", ":")) + "\n"
        for active in (False, True):
            for dark in (False, True):
                out[f"docs/img/lang/{code}{'-on' if active else ''}{'-dark' if dark else ''}.svg"] = button(code, active, dark)
    index = home((ROOT / "docs/index.html").read_text("utf-8"), texts["en"])
    out["docs/index.html"] = index
    keys = list(dict.fromkeys(RUNTIME + [k for k in APP if re.fullmatch(r"a_[tc]\d+", k)] + re.findall(r'data-i18n(?:-label|-alt|-ph)?="(\w+)"', index)))
    data = {"names": {c: n for c, (n, _) in NAMES.items()}, "english": {c: e for c, (_, e) in NAMES.items()},
            "texts": {c: {k: t[k] for k in keys} for c, t in texts.items()}}
    out["docs/strings.js"] = ("/* Written by tools/docs/build.py from tools/docs/lang: do not edit. */\nwindow.SITE_STRINGS = " +
                              json.dumps(data, ensure_ascii=False, separators=(",", ":")).replace('},"', '},\n"') + ";\n")
    out["docs/guide/langs.js"] = ("/* Written by tools/docs/build.py: do not edit. */\nwindow.DOC_LANGS = " + json.dumps(
        {c: [NAMES[c][0], t["d_offer"], t["a_open"]] for c, t in texts.items()}, ensure_ascii=False) + ";\n")
    urls = [SITE] + [SITE + slug_url(c, s) for c in NAMES for s in sorted(slugs)]
    out["docs/sitemap.xml"] = ('<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n' +
                               "".join(f"  <url><loc>{u}</loc></url>\n" for u in urls) + "</urlset>\n")
    stale = []
    for name, text in out.items():
        f = ROOT / name
        if f.exists() and f.read_text("utf-8") == text:
            continue
        stale.append(name)
        if "--check" not in sys.argv:
            f.parent.mkdir(parents=True, exist_ok=True)
            f.write_text(text, "utf-8", newline="\n")
    if "--check" in sys.argv and stale:
        sys.exit("Out of date, run tools/docs/build.py: " + ", ".join(stale))
    print(f"{len(out)} files, {len(stale)} changed")


if __name__ == "__main__":
    main()
