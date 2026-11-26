"""Normalise the bundled Maple Mono CN CJK advance from 1.2em to the usual 1em.

Maple Mono NL CN pairs a 0.6em Latin advance with a 1.2em CJK advance so that two Latin
cells line up with one Chinese cell. That is fine for code, but in UI copy it leaves every
Chinese character with ~20% more air than the system CJK font the app used before, which
reads as "letter spacing too large" next to the Classic face.

This rewrites the advance width of every full-width glyph to 1000 units and re-centres the
outline inside the narrower cell, so Chinese text keeps the same rhythm as Classic while
Latin, digits and punctuation-carrying code stay untouched.

Usage (fontTools required: python -m pip install fonttools):

    python tools/agent/tighten-cjk-font.py app/src/main/res/font/maple_mono_cn_regular.ttf
    python tools/agent/tighten-cjk-font.py app/src/main/res/font/maple_mono_cn_regular.ttf 1080

The optional second argument is the new advance in font units (default 1000 = 1em). Anything
between 1000 and 1200 keeps part of the font's original breathing room. The script only touches
glyphs still at 1200 units, so tuning means restoring the pristine upstream font first (an
unmodified copy is kept in the gitignored tools/agent/out/).
"""

import sys

from fontTools.ttLib import TTFont

WIDE_ADVANCE = 1200
DEFAULT_TARGET_ADVANCE = 1000


def is_punctuation(cp: int) -> bool:
    """Full-width punctuation is anchored to one side of its cell, so it must not be centred."""
    return (
        0x3000 <= cp <= 0x303F      # CJK symbols and punctuation (、。「」《》…)
        or 0xFE10 <= cp <= 0xFE1F   # vertical forms
        or 0xFE30 <= cp <= 0xFE4F   # CJK compatibility forms
        or 0xFF00 <= cp <= 0xFFEF   # half/full-width forms (，（）！？)
    )


def main(path: str, target: int = DEFAULT_TARGET_ADVANCE) -> None:
    font = TTFont(path)
    cmap = font.getBestCmap()
    glyf = font["glyf"]
    hmtx = font["hmtx"]

    changed = 0
    skipped = 0
    for cp, name in sorted(cmap.items()):
        advance, lsb = hmtx[name]
        if advance != WIDE_ADVANCE:
            continue

        glyph = glyf[name]
        if not hasattr(glyph, "xMax"):  # blank glyph (ideographic space): only the advance matters
            hmtx[name] = (target, lsb)
            changed += 1
            continue

        ink_width = glyph.xMax - glyph.xMin
        if ink_width > target:  # wider than the new cell: leave it alone rather than overlap
            skipped += 1
            continue

        if is_punctuation(cp):
            # Keep the ink where the designer put it inside the cell, just scale the offset.
            new_lsb = round(glyph.xMin * target / WIDE_ADVANCE)
        else:
            # Ideographs and kana are drawn centred in the em box: keep them centred.
            new_lsb = round((target - ink_width) / 2)

        dx = new_lsb - glyph.xMin
        if dx:
            if glyph.isComposite():
                for component in glyph.components:
                    component.x += dx
            else:
                glyph.coordinates.translate((dx, 0))
            glyph.xMin += dx
            glyph.xMax += dx

        hmtx[name] = (target, new_lsb)
        changed += 1

    font.save(path)
    print(f"{path}: rewrote {changed} full-width glyphs to {target} units, skipped {skipped}")


if __name__ == "__main__":
    if len(sys.argv) not in (2, 3):
        sys.exit(__doc__)
    main(sys.argv[1], int(sys.argv[2]) if len(sys.argv) == 3 else DEFAULT_TARGET_ADVANCE)
