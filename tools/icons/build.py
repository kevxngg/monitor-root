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


def paths(svgs, name, variant):
    for size in SIZES:
        f = svgs / f"{name}_{size}_{variant}.svg"
        if f.exists():
            svg = f.read_text(encoding="utf-8")
            if re.search(r"transform=|<(circle|rect|g|ellipse|polygon)\b|evenodd", svg):
                raise SystemExit(f"{f.name}: only plain paths are supported")
            return size, " ".join(re.findall(r'<path[^>]*\bd="([^"]+)"', svg))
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
