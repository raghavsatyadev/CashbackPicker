"""Generates the app's Lottie files into composeApp/src/commonMain/composeResources/files/lottie/.

Layer, group and fill/stroke names are fixed so the app can recolour them from the colour scheme
with Compottie dynamic properties, e.g. shapeLayer("confetti_3") { fill("piece", "fill") { ... } }.

    python tools/lottie/gen.py
"""

import json
import math
import random
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "composeApp/src/commonMain/composeResources/files/lottie"
FPS = 60
SIZE = 400
C = SIZE / 2

# Placeholder colours; the app replaces them at runtime.
GREEN = [0.302, 0.345, 0.667, 1]  # periwinkle #4D58AA (Charcoal Dust primary)
GOLD = [0.83, 0.63, 0.09, 1]
WHITE = [1, 1, 1, 1]

EASE_OUT = {"i": {"x": [0.2], "y": [1]}, "o": {"x": [0.3], "y": [0]}}
OVERSHOOT = {"i": {"x": [0.3], "y": [1.6]}, "o": {"x": [0.4], "y": [0]}}
LINEAR = {"i": {"x": [1], "y": [1]}, "o": {"x": [0], "y": [0]}}


def static(v):
    return {"a": 0, "k": v}


def anim(frames, ease=EASE_OUT):
    """frames: list of (t, value). Values are lists or numbers."""
    keys = []
    for i, (t, v) in enumerate(frames):
        k = {"t": t, "s": v if isinstance(v, list) else [v]}
        if i < len(frames) - 1:
            dims = len(k["s"])
            k["i"] = {"x": ease["i"]["x"] * dims, "y": ease["i"]["y"] * dims}
            k["o"] = {"x": ease["o"]["x"] * dims, "y": ease["o"]["y"] * dims}
        keys.append(k)
    return {"a": 1, "k": keys}


def transform(p=None, s=None, r=None, o=None, a=None):
    return {
        "o": o or static(100),
        "r": r or static(0),
        "p": p or static([C, C, 0]),
        "a": a or static([0, 0, 0]),
        "s": s or static([100, 100, 100]),
    }


def group_tr(p=None, s=None, r=None, o=None):
    return {
        "ty": "tr",
        "p": p or static([0, 0]),
        "a": static([0, 0]),
        "s": s or static([100, 100]),
        "r": r or static(0),
        "o": o or static(100),
        "sk": static(0),
        "sa": static(0),
    }


def fill(color, name="fill"):
    return {"ty": "fl", "nm": name, "c": static(color), "o": static(100), "r": 1}


def stroke(color, width, name="stroke"):
    return {"ty": "st", "nm": name, "c": static(color), "o": static(100), "w": static(width), "lc": 2, "lj": 2}


def ellipse(d):
    return {"ty": "el", "nm": "shape", "p": static([0, 0]), "s": static([d, d])}


def rect(w, h, r=0):
    return {"ty": "rc", "nm": "shape", "p": static([0, 0]), "s": static([w, h]), "r": static(r)}


def path(points, closed=False):
    zeros = [[0, 0] for _ in points]
    return {"ty": "sh", "nm": "path", "ks": static({"c": closed, "v": points, "i": zeros, "o": zeros})}


def group(name, items, tr=None):
    return {"ty": "gr", "nm": name, "it": items + [tr or group_tr()]}


def layer(ind, name, shapes, ks, op):
    return {
        "ddd": 0,
        "ind": ind,
        "ty": 4,
        "nm": name,
        "sr": 1,
        "ks": ks,
        "ao": 0,
        "shapes": shapes,
        "ip": 0,
        "op": op,
        "st": 0,
        "bm": 0,
    }


def comp(name, op, layers):
    # Lottie draws the first layer on top, so callers list layers top to bottom.
    for i, lay in enumerate(layers, start=1):
        lay["ind"] = i
    return {"v": "5.7.4", "fr": FPS, "ip": 0, "op": op, "w": SIZE, "h": SIZE, "nm": name, "ddd": 0, "assets": [], "layers": layers}


def celebrate():
    op = 120
    rnd = random.Random(7)
    layers = []

    # Check mark drawn on with a trim path once the badge lands.
    check = group(
        "mark",
        [
            path([[-34, 2], [-10, 26], [38, -24]]),
            {"ty": "tm", "nm": "trim", "s": static(0), "e": anim([(22, 0), (44, 100)]), "o": static(0), "m": 1},
            stroke(WHITE, 16),
        ],
    )
    layers.append(layer(0, "check", [check], transform(), op))

    # Badge circle scales in with an overshoot.
    badge = group("circle", [ellipse(150), fill(GREEN)])
    layers.append(
        layer(0, "badge", [badge], transform(s=anim([(0, [0, 0, 100]), (24, [100, 100, 100])], OVERSHOOT)), op)
    )

    # Ring expands and fades behind the badge.
    ring = group("ring", [ellipse(150), stroke(GREEN, 6)])
    layers.append(
        layer(
            0,
            "ring",
            [ring],
            transform(
                s=anim([(12, [100, 100, 100]), (60, [230, 230, 100])]),
                o=anim([(12, 90), (60, 0)]),
            ),
            op,
        )
    )

    # Coins pop up and fall, gold.
    for i in range(4):
        angle = math.radians(-90 + (i - 1.5) * 34)
        dx, rise = math.cos(angle) * 120, 140 + rnd.uniform(-15, 15)
        piece = group("piece", [ellipse(26), fill(GOLD)], group_tr(s=anim([(0, [100, 100]), (30, [30, 100]), (60, [100, 100]), (90, [30, 100])], LINEAR)))
        rim = group("rim", [ellipse(26), stroke([0.6, 0.45, 0.05, 1], 3)])
        layers.append(
            layer(
                0,
                f"coin_{i}",
                [rim, piece],
                transform(
                    p=anim(
                        [(14, [C, C, 0]), (40, [C + dx * 0.7, C - rise, 0]), (110, [C + dx, C + 160, 0])],
                    ),
                    o=anim([(13, 0), (16, 100), (95, 100), (115, 0)]),
                ),
                op,
            )
        )

    # Confetti bursts out from behind the badge and drifts down.
    for i in range(12):
        angle = math.radians(i * 30 + rnd.uniform(-10, 10))
        dist = rnd.uniform(120, 170)
        bx, by = C + math.cos(angle) * dist, C + math.sin(angle) * dist
        shape = rect(14, 8, 2) if i % 3 else ellipse(10)
        piece = group("piece", [shape, fill(GOLD if i % 2 else GREEN)])
        spin = rnd.choice([-1, 1]) * rnd.uniform(240, 540)
        layers.append(
            layer(
                0,
                f"confetti_{i}",
                [piece],
                transform(
                    p=anim([(10, [C, C, 0]), (40, [bx, by, 0]), (118, [bx + rnd.uniform(-20, 20), by + 110, 0])]),
                    r=anim([(10, 0), (118, spin)], LINEAR),
                    o=anim([(9, 0), (12, 100), (90, 100), (118, 0)]),
                ),
                op,
            )
        )
    return comp("celebrate", op, layers)


def scan_hero():
    op = 120
    layers = []

    # Scan line sweeps down and back.
    line = group("line", [rect(196, 6, 3), fill(GREEN)])
    layers.append(
        layer(
            0,
            "line",
            [line],
            transform(p=anim([(0, [C, 112, 0]), (60, [C, 288, 0]), (120, [C, 112, 0])], {"i": {"x": [0.45], "y": [1]}, "o": {"x": [0.55], "y": [0]}})),
            op,
        )
    )

    # Corner brackets breathe slightly.
    L, A = 110, 44  # half-size of the frame, bracket arm length
    corners = []
    for sx in (-1, 1):
        for sy in (-1, 1):
            corners.append(path([[sx * L, sy * (L - A)], [sx * L, sy * L], [sx * (L - A), sy * L]]))
    frame = group("corners", corners + [stroke(GREEN, 12)])
    layers.append(
        layer(
            0,
            "frame",
            [frame],
            transform(s=anim([(0, [100, 100, 100]), (60, [104, 104, 100]), (120, [100, 100, 100])], {"i": {"x": [0.45], "y": [1]}, "o": {"x": [0.55], "y": [0]}})),
            op,
        )
    )

    # A QR-like pattern: three finder squares and a scatter of modules.
    rnd = random.Random(3)
    dots = []
    for fx, fy in ((-60, -60), (60, -60), (-60, 60)):
        dots.append(group("finder", [rect(44, 44, 6), stroke(GOLD, 7)], group_tr(p=static([fx, fy]))))
        dots.append(group("finder", [rect(16, 16, 3), fill(GOLD)], group_tr(p=static([fx, fy]))))
    for gx in range(-2, 4):
        for gy in range(-2, 4):
            x, y = gx * 20 + 10, gy * 20 + 10
            if (x < -30 and y < -30) or (x > 30 and y < -30) or (x < -30 and y > 30):
                continue
            if rnd.random() < 0.5:
                dots.append(group("module", [rect(14, 14, 3), fill(GOLD)], group_tr(p=static([x, y]))))
    layers.append(layer(0, "dots", [group("code", dots)], transform(o=static(70)), op))
    return comp("scan_hero", op, layers)


def main():
    from scenes import SCENES  # themed scenes; imported late because they reuse these helpers

    OUT.mkdir(parents=True, exist_ok=True)
    items = [("celebrate", celebrate()), ("scan_hero", scan_hero())]
    items += [(name, build()) for name, build in SCENES.items()]
    for name, data in items:
        target = OUT / f"{name}.json"
        target.write_text(json.dumps(data, separators=(",", ":")), encoding="utf-8")
        print(f"wrote {target} ({target.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
