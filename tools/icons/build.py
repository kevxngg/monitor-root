"""Writes app/.../Ico.kt from the SVG files of Fluent UI System Icons (Microsoft, MIT).

    npm pack @fluentui/svg-icons      (and extract it)
    python tools/icons/build.py <folder with the .svg files>

The list of icons is icons.txt; add a line there and run this again.
"""
import re
import sys
from pathlib import Path

HERE = Path(__file__).parent
OUT = HERE.parents[1] / "app/src/main/java/com/kevxngg/monitorroot/Ico.kt"
SIZES = (24, 20, 28, 16, 32)


NUMBER = re.compile(r"[-+]?(?:\d+\.?\d*|\.\d+)")
ARGS = dict(m=2, l=2, h=1, v=1, c=6, s=4, q=4, t=2, a=7, z=0)


def commands(d):
    """(letter, numbers) of each step; the two flags of an arc are one digit and may have no separator."""
    for c, text in re.findall(r"([A-Za-z])([^A-Za-z]*)", d):
        n, v, i = ARGS[c.lower()], [], 0
        while i < len(text):
            if text[i] in " ,\n":
                i += 1
            elif n == 7 and len(v) % 7 in (3, 4):
                v.append(float(text[i]))
                i += 1
            else:
                m = NUMBER.match(text, i)
                v.append(float(m[0]))
                i = m.end()
        yield c, v[:n]
        for k in range(n, len(v), n or 1):
            yield {"m": "l", "M": "L"}.get(c, c), v[k:k + n]


def absolute(d):
    """The same figure with M L C Q A Z only. Android 10 draws relative steps in the wrong place (issue #24)."""
    x = y = sx = sy = 0
    ctrl, out = None, []
    for c, v in commands(d):
        k = c.lower()
        if k == "z":
            out.append("Z")
            x, y, ctrl = sx, sy, None
            continue
        ox, oy = (x, y) if c.islower() else (0, 0)
        if k == "h":
            k, v = "l", [v[0] + ox, y]
        elif k == "v":
            k, v = "l", [x, v[0] + oy]
        elif k == "a":
            v = v[:5] + [v[5] + ox, v[6] + oy]
        else:
            v = [n + (oy if i % 2 else ox) for i, n in enumerate(v)]
        if k in "st":
            k = "c" if k == "s" else "q"
            px, py = ctrl[1:] if ctrl and ctrl[0] == k else (x, y)
            v = [2 * x - px, 2 * y - py] + v
        if out and out[-1] == "Z" and k != "m":
            out.append(f"M{x:g} {y:g}")
        out.append(k.upper() + " ".join(f"{round(n, 3):.3f}".rstrip("0").rstrip(".") for n in v))
        ctrl = (k, *v[-4:-2]) if k in "cq" else None
        x, y = v[-2:]
        if k == "m":
            sx, sy = x, y
    return "".join(out)


def paths(svgs, name, variant):
    for size in SIZES:
        f = svgs / f"{name}_{size}_{variant}.svg"
        if f.exists():
            svg = f.read_text(encoding="utf-8")
            if re.search(r"transform=|<(circle|rect|g|ellipse|polygon)\b|evenodd", svg):
                raise SystemExit(f"{f.name}: only plain paths are supported")
            return size, "".join(absolute(d) for d in re.findall(r'<path[^>]*\bd="([^"]+)"', svg))
    raise SystemExit(f"missing icon: {name} ({variant})")


def main():
    svgs = Path(sys.argv[1])
    regular, filled = [], []
    for line in (HERE / "icons.txt").read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        name, fluent, *flags = line.split()
        size, d = paths(svgs, fluent, "regular")
        mirror = ", mirror = true" if "mirror" in flags else ""
        regular.append(f'    val {name} by icon({size}, "{d}"{mirror})')
        if "+" in flags:
            size, d = paths(svgs, fluent, "filled")
            filled.append(f'        val {name} by icon({size}, "{d}")')
    OUT.write_text(f'''package com.kevxngg.monitorroot

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

// Written by tools/icons/build.py: change tools/icons/icons.txt instead of this file.

/**
 * The icons of the app: Fluent UI System Icons, the set of Windows 11.
 * Copyright (c) Microsoft Corporation, MIT license (THIRD_PARTY.md, also inside the app).
 */
object Ico {{
{chr(10).join(regular)}

    /** Solid variant, for the page or option that is selected. */
    object Filled {{
{chr(10).join(filled)}
    }}
}}

/** Read from its path the first time it is drawn. [mirror]: turned around in right-to-left languages. */
private fun icon(size: Int, path: String, mirror: Boolean = false): Lazy<ImageVector> = lazy(LazyThreadSafetyMode.PUBLICATION) {{
    ImageVector.Builder(
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = size.toFloat(), viewportHeight = size.toFloat(), autoMirror = mirror,
    ).addPath(addPathNodes(path), fill = SolidColor(Color.Black)).build()
}}
''', encoding="utf-8", newline="\n")
    print(f"{len(regular)} icons, {len(filled)} filled")


main()
