"""Text of the Telegram post for a release: python caption.py <version> <notes.md> <release url> (HTML on stdout)."""
import html
import re
import sys

LIMIT = 1000  # Telegram allows 1024 characters in a caption, not counting the tags
ICONS = {"New": "🚀", "Changes": "🔧", "Improvements": "🔧", "Fixes": "🐞"}


def caption(version, notes, url):
    out = [f"✨ <b>Monitor Root {html.escape(version)}</b> ✨"]
    tail = f'📋 <a href="{html.escape(url)}">Full changelog</a>\n🌐 <a href="https://kevxngg.github.io/monitor-root/">Website</a>'
    size = lambda parts: len(html.unescape(re.sub(r"<[^>]+>", "", "\n".join(parts + ["", tail]))).encode("utf-16-le")) // 2
    title = None
    for line in notes.splitlines():
        line = line.strip()
        if line.startswith("#"):
            name = line.lstrip("# ")
            title = f"{ICONS.get(name, '▫️')} <b>{html.escape(name)}</b>"
        elif line.startswith(("- ", "* ")):
            text = re.sub(r"\[([^\]]+)\]\([^)]*\)", r"\1", line[2:]).replace("**", "").replace("`", "")
            text = text.split(". ")[0].rstrip(".")  # The first sentence: the rest is in the changelog
            add = (["", title] if title else []) + ["▫️ " + html.escape(text, quote=False)]
            if size(out + add) > LIMIT:
                break
            out += add
            title = None
    return "\n".join(out + ["", tail])


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8", newline="\n")
    sys.stdout.write(caption(sys.argv[1], open(sys.argv[2], encoding="utf-8").read(), sys.argv[3]))
