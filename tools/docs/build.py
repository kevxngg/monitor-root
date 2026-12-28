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

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
REPO = "https://github.com/kevxngg/monitor-root"
SITE = "https://kevxngg.github.io/monitor-root/"
APK = REPO + "/releases/latest/download/MonitorRoot.apk"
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
RUNTIME = ["title", "lang_label", "v_latest", "v_ver"]


def load():
    rows = [l.split("\t") for l in (ROOT / "app/src/main/assets/i18n.tsv").read_text("utf-8").splitlines() if l]
    cols, terms = rows[0], {r[0]: r for r in rows}
    texts = {}
    for code in NAMES:
        raw = json.loads((HERE / f"lang/{code}.json").read_text("utf-8"))
        i = cols.index(code)
        # {v} is filled in the page with the version
        texts[code] = {k: re.sub(r"\{([^{}]{2,})\}", lambda m: terms[m[1]][i], v) for k, v in raw.items()}
    want = set(texts["en"])
    for code, t in texts.items():
        if set(t) != want or not all(v.strip() for v in t.values()):
            sys.exit(f"{code}: missing or extra texts {sorted(want ^ set(t))}")
    return texts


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

def access_table(t, mark="✓"):
    rows = [("acc1", 1, 1, 1), ("acc2", 1, 1, 0), ("acc3", 1, 1, 0), ("acc4", 1, 0, 0)]
    return [[t[k]] + [mark if x else "" for x in on] for k, *on in rows]


def guide_url(code):
    return "guide/" + ("" if code == "en" else code + "/")


def readme(code, t, basic):
    up = "" if code == "en" else "../"
    shots = " ".join(
        f'<img src="{up}docs/img/l10n/{code}/{k}.jpg" width="31%" alt="{html.escape(a)}">'
        for k, a in (("processes", t["f1"]), ("memory", t["f2"]), ("history", t["f_hist"])))
    o = [
        '<div align="center">', "", f'<img src="{up}docs/img/logo.svg" width="112" alt="Monitor Root">', "",
        "# Monitor Root", "", f"**{t['hero_tag']}**", "", bar(code), "",
        f"[![{t['v_latest']}](https://img.shields.io/github/v/release/kevxngg/monitor-root?display_name=release&label={quote(t['v_latest'])}&color=4C9DFF)]({REPO}/releases/latest)",
        f"[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-2A2F37)](#{'install' if code == 'en' else 'monitor-root'})",
        f"[![AGPL v3](https://img.shields.io/badge/AGPL-v3-2A2F37)]({up}LICENSE)", "",
        f"**[{t['cta_download']}]({APK})** · [{t['site']}]({SITE}?lang={code}) · [{t['nav_guide']}]({SITE}{guide_url(code)}) · "
        f"[{t['n_all']}]({REPO}/releases) · [{t['a6l']}]({REPO}/issues/new)", "",
        shots, "", "</div>", "",
    ]
    if code == "ar":
        o += ['<div dir="rtl">', ""]
    o += [t["hero_lead"], "", f"## {t['nav_features']}", "", "| | |", "|---|---|"]
    o += [f"| **{t['f' + k]}** | {t['f' + k + ('p' if k[0] != '_' else '_p')]} |" for k in FEATURES]
    o += ["", f"## {t['r_access']}", "", f"| | Root | Shizuku | {basic} |", "|---|:---:|:---:|:---:|"]
    o += ["| " + " | ".join(r) + " |" for r in access_table(t)]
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

def rich(s):
    s = html.escape(s, quote=False)
    s = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", s)
    return re.sub(r"\[(.+?)\]\((.+?)\)", r'<a href="\2">\1</a>', s)


def guide(code, t, basic):
    up = "../" if code == "en" else "../../"
    p = lambda *keys: "".join(f"<p>{rich(t[k])}</p>" for k in keys)
    shot = lambda k, alt: (f'<img class="gshot" src="{up}img/l10n/{code}/{k}.jpg" width="720" height="1493" loading="lazy" alt="{html.escape(alt)}">')
    steps = "<ol>" + "".join(f"<li><strong>{rich(t[f'i{i}'])}.</strong> {rich(t[f'i{i}p'])}</li>" for i in range(1, 5)) + "</ol>"
    steps = steps.replace(rich(t["i1p"]), rich(t["i1p"]) + f' <a href="{APK}">{t["cta_download"]}</a>', 1)
    table = ('<div class="gtable"><table><thead><tr><th></th><th>Root</th><th>Shizuku</th><th>' + basic + "</th></tr></thead><tbody>" +
             "".join("<tr>" + "".join(f"<td>{c}</td>" for c in r) + "</tr>" for r in access_table(t)) + "</tbody></table></div>")
    parts = [
        ("install", t["nav_install"], p("i_intro") + steps, ""),
        ("access", t["r_access"], p("g_access") + table, ""),
        ("processes", t["f1"], p("f1p", "g_proc1", "g_proc2", "g_proc3"), shot("processes", t["f1"])),
        ("performance", t["f2"], p("g_perf"), shot("memory", t["f2"])),
        ("history", t["f_hist"], p("f_hist_p", "g_hist1", "g_hist2"), shot("history", t["f_hist"])),
        ("network", t["f_net"], p("f_net_p", "g_net"), ""),
        ("battery", t["f5"], p("f5p", "g_batt"), ""),
        ("startup", t["f7"], p("g_start"), ""),
        ("floating", t["f3"], p("g_float"), ""),
        ("games", t["f4"], p("g_game") + f'<p class="gnote">{rich(t["g_diablo"])}</p>', ""),
        ("look", t["f_look"], p("f_look_p", "g_look"), ""),
        ("alerts", t["f11"], p("g_alert"), ""),
        ("privacy", t["g_priv"], p("a5"), ""),
        ("help", t["g_help"], p("g_help1", "g_help2") + f'<p>{rich(t["a6"])} <a href="{REPO}/issues/new">{t["a6l"]}</a></p>', ""),
    ]
    toc = "".join(f'<li><a href="#{i}">{rich(h)}</a></li>' for i, h, *_ in parts)
    body = "".join(f'<section id="{i}"{" class=has-shot" if im else ""}><div><h2>{rich(h)}</h2>{b}</div>{im}</section>' for i, h, b, im in parts)
    langs = "".join(
        f'<li><a href="{up}{guide_url(c)}" lang="{c}" hreflang="{c}"{" aria-current=page" if c == code else ""}>{n}</a></li>' for c, (n, _) in NAMES.items())
    alts = "".join(f'<link rel="alternate" hreflang="{c}" href="{SITE}{guide_url(c)}">\n' for c in NAMES)
    title = f"{t['nav_guide']} · Monitor Root"
    return f"""<!DOCTYPE html>
<html lang="{code}"{' dir="rtl"' if code == "ar" else ""}>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>{title}</title>
<meta name="description" content="{html.escape(t['g_intro'])}">
<link rel="canonical" href="{SITE}{guide_url(code)}">
{alts}<link rel="alternate" hreflang="x-default" href="{SITE}guide/">
<meta name="theme-color" content="#0E1013">
<meta property="og:type" content="article">
<meta property="og:title" content="{title}">
<meta property="og:description" content="{html.escape(t['g_intro'])}">
<meta property="og:image" content="{SITE}img/bg-poster.jpg?v=2">
<link rel="icon" href="{up}img/logo.svg">
<link rel="stylesheet" href="{up}site.css?v=9">
<script>try{{localStorage.setItem("monitor-site-lang","{code}")}}catch(e){{}}</script>
</head>
<body class="guide">
<header class="ghead"><div class="ghead__in">
<a class="player" href="{up}"><img src="{up}img/logo.svg" width="34" height="34" alt=""><b>Monitor Root</b></a>
<details class="glang"><summary>{NAMES[code][0]}</summary><ul>{langs}</ul></details>
<a class="play" href="{APK}">{t['cta_download']}</a>
</div></header>
<div class="gwrap">
<nav class="gtoc" aria-label="{html.escape(t['nav_label'])}"><ul>{toc}</ul></nav>
<main>
<h1>{t['nav_guide']}</h1>
<p class="glead">{rich(t['g_intro'])}</p>
{body}
</main>
</div>
<footer class="foot"><p>{rich(t['lic'])}</p><p>{rich(t['foot'])}</p></footer>
</body>
</html>
"""


def home(page, t):
    """The English text of the home page is written in the page itself, for search engines."""
    page = re.sub(r'(data-i18n="(\w+)"[^>]*>)[^<]*(?=<)', lambda m: m[1] + html.escape(t[m[2]], quote=False), page)
    return re.sub(r"<title>.*?</title>", f"<title>{t['title']}</title>", page, count=1)


def main():
    texts, out = load(), {}
    rows = [l.split("\t") for l in (ROOT / "app/src/main/assets/i18n.tsv").read_text("utf-8").splitlines() if l]
    basic = dict(zip(rows[0], next(r for r in rows if r[0] == "Básico")))
    for code, t in texts.items():
        out["README.md" if code == "en" else f"readme/README.{code}.md"] = readme(code, t, basic[code])
        out[f"docs/{guide_url(code)}index.html"] = guide(code, t, basic[code])
        for active in (False, True):
            for dark in (False, True):
                out[f"docs/img/lang/{code}{'-on' if active else ''}{'-dark' if dark else ''}.svg"] = button(code, active, dark)
    index = home((ROOT / "docs/index.html").read_text("utf-8"), texts["en"])
    out["docs/index.html"] = index
    keys = list(dict.fromkeys(RUNTIME + re.findall(r'data-i18n(?:-label|-alt)?="(\w+)"', index)))
    data = {"names": {c: n for c, (n, _) in NAMES.items()}, "english": {c: e for c, (_, e) in NAMES.items()},
            "texts": {c: {k: t[k] for k in keys} for c, t in texts.items()}}
    out["docs/strings.js"] = ("/* Written by tools/docs/build.py from tools/docs/lang: do not edit. */\nwindow.SITE_STRINGS = " +
                              json.dumps(data, ensure_ascii=False, separators=(",", ":")).replace('},"', '},\n"') + ";\n")
    urls = [SITE] + [SITE + guide_url(c) for c in NAMES]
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
