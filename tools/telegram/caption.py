"""Text of the Telegram post for a release (HTML on stdout), in the same style as COPG Next:
python caption.py <version> <branch> <commit> <release url> <workflow run url>."""
import html
import sys


def caption(version, branch, commit, release, run):
    version, branch, commit, release, run = map(html.escape, (version, branch, commit[:8], release, run))
    return (
        f"✨ <b>Monitor Root {version}</b> ✨\n\n"
        "🚀 <b>Release Build</b>\n"
        f"▫️ <b>Version</b>: {version}\n"
        f"▫️ <b>Branch</b>: {branch}\n"
        f"▫️ <b>Commit</b>: {commit}\n\n"
        f'📋 <b><a href="{release}">Full Changelog</a></b>\n\n'
        f'🔗 <a href="{run}">View Workflow Run</a>'
    )


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8", newline="\n")
    sys.stdout.write(caption(*sys.argv[1:]))
