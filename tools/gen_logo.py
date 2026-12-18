# SPDX-License-Identifier: GPL-3.0-or-later

# /// script
# requires-python = ">=3.11"
# ///
"""Writes Ultra Fruit's picture, a slice of orange seen from the front (its rind, the white
pith inside it and nine segments), in the forms it is used in:

  app/res/drawable/ic_launcher_foreground.xml   the launcher icon, in its colours
  app/res/drawable/ic_launcher_monochrome.xml   one colour for themed icons
  assets/ultrafruit-logo.svg                    the same picture for the web, on black, 400
                                                wide; scripts/build-installer.sh makes the
                                                iOS helper's icon of it, one layer per colour

The shapes are those of app/src/dev/ultrafruit/panel/BootAnimation.java, in its units (the
slice 200 wide, its middle at 0, 0); change them there and here together.

usage: python tools/gen_logo.py      (from anywhere; writes into the repository)
"""
import math
import os

RIND, PITH, FLESH = "#FF7A00", "#FFF1DC", "#FFAE1F"
R_RIND, R_PITH = 100, 89          # the rind's outside and inside
SEGMENTS, R_FLESH, GAP = 9, 80, 6  # each segment: out to R_FLESH, GAP from either of its edges
ROUND = 6                          # its corners are rounded by a stroke this wide, in its colour


def n(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return "0" if s == "-0" else s


def circle(r):
    return f"M{n(-r)},0A{n(r)},{n(r)} 0 1 0 {n(r)},0A{n(r)},{n(r)} 0 1 0 {n(-r)},0Z"


def segment(i):
    """Segment i, clockwise from the top: between two rays GAP inside its edges, out to the flesh's arc."""
    step = 2 * math.pi / SEGMENTS
    a0 = -math.pi / 2 + i * step
    a1, mid = a0 + step, a0 + step / 2
    apex = GAP / math.sin(step / 2)
    turn = math.asin(GAP / R_FLESH)
    p = lambda r, a: f"{n(r * math.cos(a))},{n(r * math.sin(a))}"
    return (f"M{p(apex, mid)}L{p(R_FLESH, a0 + turn)}"
            f"A{R_FLESH},{R_FLESH} 0 0 1 {p(R_FLESH, a1 - turn)}Z")


FLESH_PATH = "".join(segment(i) for i in range(SEGMENTS))


def drawable(paths, scale, comment):
    lines = [f'<?xml version="1.0" encoding="utf-8"?>',
             f"<!-- Written by tools/gen_logo.py: {comment} -->",
             '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             '    android:width="108dp"', '    android:height="108dp"',
             '    android:viewportWidth="108"', '    android:viewportHeight="108">',
             f'    <group android:translateX="54" android:translateY="54" android:scaleX="{scale}" android:scaleY="{scale}">']
    lines += ["        " + p for p in paths]
    lines += ["    </group>", "</vector>", ""]
    return "\n".join(lines)


def main():
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
    # In the icon's 108 x 108 canvas the launcher shows the middle 72, masked to a circle as
    # small as 66 across: the slice 58 across.
    scale = 0.29
    seg = (f'<path android:fillColor="{FLESH}" android:strokeColor="{FLESH}" android:strokeWidth="{ROUND}" '
           f'android:strokeLineJoin="round" android:pathData="{FLESH_PATH}" />')
    colour = [f'<path android:fillColor="{RIND}" android:pathData="{circle(R_RIND)}" />',
              f'<path android:fillColor="{PITH}" android:pathData="{circle(R_PITH)}" />', seg]
    with open(os.path.join(root, "app/res/drawable/ic_launcher_foreground.xml"), "w", newline="\n") as f:
        f.write(drawable(colour, scale, "the slice of orange, in its colours."))
    mono = [f'<path android:fillColor="#FFFFFF" android:fillType="evenOdd" android:pathData="{circle(R_RIND)}{circle(R_PITH)}" />',
            seg.replace(FLESH, "#FFFFFF")]
    with open(os.path.join(root, "app/res/drawable/ic_launcher_monochrome.xml"), "w", newline="\n") as f:
        f.write(drawable(mono, scale, "the slice in one colour, for themed icons and notifications."))
    # The web's: one colour a line, as build-installer.sh splits it.
    svg = ['<svg xmlns="http://www.w3.org/2000/svg" width="400" height="400" viewBox="-200 -200 400 400">',
           '<rect x="-200" y="-200" width="400" height="400" fill="#000000"/>',
           '<g transform="scale(1.2)">',
           f'<path fill="{RIND}" d="{circle(R_RIND)}"/>',
           f'<path fill="{PITH}" d="{circle(R_PITH)}"/>',
           f'<path fill="{FLESH}" stroke="{FLESH}" stroke-width="{ROUND}" stroke-linejoin="round" d="{FLESH_PATH}"/>',
           "</g>", "</svg>", ""]
    os.makedirs(os.path.join(root, "assets"), exist_ok=True)
    with open(os.path.join(root, "assets/ultrafruit-logo.svg"), "w", newline="\n") as f:
        f.write("\n".join(svg))


if __name__ == "__main__":
    main()
