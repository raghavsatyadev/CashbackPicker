"""Themed Lottie scenes (Phase 1). Our own work; see composeResources/files/lottie/CREDITS.md.

Every layer is named after its colour role so ThemedLottie can recolour it from the scheme:
  primary, reward, surface, outline, onprimary, error
Inside a layer every shape group is named "g", with its paint named "fill" or "stroke".
"""

import math

from gen import C, EASE_OUT, LINEAR, OVERSHOOT, anim, comp, ellipse, group_tr, layer, path, rect, static, transform

PH = [0.5, 0.5, 0.5, 1]  # placeholder; the app replaces every colour
SMOOTH = {"i": {"x": [0.45], "y": [1]}, "o": {"x": [0.55], "y": [0]}}


def fl():
    return {"ty": "fl", "nm": "fill", "c": static(PH), "o": static(100), "r": 1}


def st(w):
    return {"ty": "st", "nm": "stroke", "c": static(PH), "o": static(100), "w": static(w), "lc": 2, "lj": 2}


def g(items, tr=None):
    return {"ty": "gr", "nm": "g", "it": items + [tr or group_tr()]}


def lay(role, groups, op, **ks):
    return layer(0, role, groups, transform(**ks), op)


def trim(frames, ease=EASE_OUT):
    return {"ty": "tm", "nm": "trim", "s": static(0), "e": anim(frames, ease), "o": static(0), "m": 1}


def pos(x, y):
    return static([x, y, 0])


def bob(x, y, dy, op, ease=SMOOTH):
    half = op // 2
    return anim([(0, [x, y, 0]), (half, [x, y - dy, 0]), (op, [x, y, 0])], ease)


def card(w, h, role_fill=True, stroke_w=0):
    items = [rect(w, h, h * 0.12)]
    items.append(fl() if role_fill else st(stroke_w))
    return g(items)


def onboard_wallet():
    op = 180
    layers = []
    # Gold "best" badge pops on the front card, then rests.
    badge = g([ellipse(54), fl()])
    check = g([path([[-12, 0], [-3, 10], [14, -10]]), trim([(40, 0), (62, 100)]), st(7)])
    layers.append(lay("onprimary", [check], op, p=pos(C + 78, C - 6)))
    layers.append(
        lay("reward", [badge], op, p=pos(C + 78, C - 6), s=anim([(24, [0, 0, 100]), (44, [100, 100, 100])], OVERSHOOT))
    )
    # Three cards fan out from a stack and settle; the front one is primary.
    fan = [(-14, 30, "surface"), (-6, 15, "outline"), (0, 0, "primary")]
    for angle, dy, role in reversed(fan):
        layers.append(
            lay(
                role,
                [card(210, 132)],
                op,
                p=anim([(0, [C, C + 40, 0]), (30, [C, C + dy - 10, 0]), (120, [C, C + dy - 18, 0]), (op, [C, C + 40, 0])], SMOOTH),
                r=anim([(0, 0), (30, angle), (120, angle), (op, 0)], SMOOTH),
            )
        )
    return comp("onboard_wallet", op, layers)


def onboard_scan():
    op = 150
    layers = []
    line = g([rect(150, 6, 3), fl()])
    layers.append(lay("primary", [line], op, p=anim([(0, [C, 130, 0]), (75, [C, 262, 0]), (op, [C, 130, 0])], SMOOTH)))
    qr = []
    for fx, fy in ((-40, -40), (40, -40), (-40, 40)):
        qr.append(g([rect(34, 34, 5), st(6)], group_tr(p=static([fx, fy]))))
    for i, (x, y) in enumerate([(10, 10), (30, 30), (40, 10), (10, 40), (-10, 0), (0, -20), (20, -10)]):
        qr.append(g([rect(12, 12, 2), fl()], group_tr(p=static([x, y]))))
    layers.append(lay("reward", qr, op, p=pos(C, C + 6), s=anim([(0, [96, 96, 100]), (75, [104, 104, 100]), (op, [96, 96, 100])], SMOOTH)))
    phone = g([rect(190, 300, 34), st(10)])
    layers.append(lay("outline", [phone], op, p=pos(C, C)))
    return comp("onboard_scan", op, layers)



def thinking():
    op = 60
    layers = []
    for i, role in enumerate(("primary", "reward", "primary")):
        t0 = i * 8
        y = anim([(t0, [C + (i - 1) * 60, C, 0]), (t0 + 15, [C + (i - 1) * 60, C - 36, 0]), (t0 + 30, [C + (i - 1) * 60, C, 0])], SMOOTH)
        layers.append(lay(role, [g([ellipse(36), fl()])], op, p=y))
    return comp("thinking", op, layers)


def burst(role, n, r0, r1, t0, op, size=14):
    out = []
    for i in range(n):
        a = math.radians(i * 360 / n)
        x0, y0 = C + math.cos(a) * r0, C + math.sin(a) * r0
        x1, y1 = C + math.cos(a) * r1, C + math.sin(a) * r1
        out.append(
            lay(
                role,
                [g([ellipse(size), fl()])],
                op,
                p=anim([(t0, [x0, y0, 0]), (t0 + 30, [x1, y1, 0])]),
                o=anim([(t0 - 1, 0), (t0, 100), (t0 + 22, 100), (t0 + 34, 0)], LINEAR),
            )
        )
    return out


def milestone_unlocked():
    op = 110
    layers = []
    star = []
    pts = []
    for i in range(10):
        r = 70 if i % 2 == 0 else 32
        a = math.radians(-90 + i * 36)
        pts.append([math.cos(a) * r, math.sin(a) * r])
    star.append(g([path(pts, closed=True), fl()]))
    layers.append(lay("onprimary", star, op, s=anim([(16, [0, 0, 100]), (36, [100, 100, 100])], OVERSHOOT), r=anim([(16, -40), (40, 0)])))
    sunny = g([{"ty": "sr", "nm": "shape", "sy": 1, "d": 1, "pt": static(12), "p": static([0, 0]), "r": static(0),
                "ir": static(80), "is": static(30), "or": static(100), "os": static(30)}, fl()])
    layers.append(lay("reward", [sunny], op, s=anim([(0, [0, 0, 100]), (22, [100, 100, 100])], OVERSHOOT), r=anim([(0, 0), (op, 60)], LINEAR)))
    layers += burst("primary", 10, 90, 170, 20, op)
    return comp("milestone_unlocked", op, layers)


def cap_reached():
    op = 100
    layers = []
    ring = g([ellipse(180), trim([(0, 0), (50, 100)]), st(18)])
    layers.append(lay("reward", [ring], op, r=static(-90), s=anim([(50, [100, 100, 100]), (64, [108, 108, 100]), (80, [100, 100, 100])], OVERSHOOT)))
    base = g([ellipse(180), st(18)])
    layers.append(lay("surface", [base], op))
    return comp("cap_reached", op, layers)


def fee_waived():
    op = 110
    layers = []
    strike = g([path([[-70, 0], [70, 0]]), trim([(30, 0), (52, 100)]), st(10)])
    layers.append(lay("error", [strike], op, p=pos(C, C - 30)))
    lines = [g([rect(110 - i * 20, 10, 5), fl()], group_tr(p=static([0, -30 + i * 30]))) for i in range(3)]
    layers.append(lay("outline", lines, op))
    paper = g([rect(180, 220, 18), fl()])
    layers.append(lay("surface", [paper], op, s=anim([(0, [80, 80, 100]), (20, [100, 100, 100])], OVERSHOOT)))
    check = g([path([[-14, 0], [-4, 11], [16, -12]]), trim([(60, 0), (80, 100)]), st(8)])
    layers.insert(0, lay("onprimary", [check], op, p=pos(C + 80, C + 90)))
    layers.insert(1, lay("reward", [g([ellipse(64), fl()])], op, p=pos(C + 80, C + 90), s=anim([(54, [0, 0, 100]), (72, [100, 100, 100])], OVERSHOOT)))
    return comp("fee_waived", op, layers)


def empty_wallet():
    op = 150
    layers = []
    pocket = g([rect(240, 120, 26), fl()])
    layers.append(lay("surface", [pocket], op, p=pos(C, C + 60)))
    layers.append(lay("primary", [card(190, 120)], op, p=bob(C, C - 10, 26, op), r=anim([(0, -4), (75, 4), (op, -4)], SMOOTH)))
    layers.append(lay("outline", [card(190, 120)], op, p=bob(C - 20, C + 4, 14, op), r=static(-10)))
    return comp("empty_wallet", op, layers)


def empty_history():
    op = 160
    layers = []
    glass = [g([ellipse(70), st(12)]), g([path([[24, 24], [52, 52]]), st(14)])]
    layers.append(
        lay("primary", glass, op, p=anim([(0, [C - 50, C - 20, 0]), (80, [C + 50, C + 20, 0]), (op, [C - 50, C - 20, 0])], SMOOTH))
    )
    rows = []
    for i in range(4):
        y = -75 + i * 50
        rows.append(g([ellipse(30), fl()], group_tr(p=static([-90, y]))))
        rows.append(g([rect(140 - (i % 2) * 40, 14, 7), fl()], group_tr(p=static([10 - (i % 2) * 20, y]))))
    layers.append(lay("surface", rows, op))
    return comp("empty_history", op, layers)


def scanner_unavailable():
    op = 120
    layers = []
    slash = g([path([[-90, -90], [90, 90]]), st(14)])
    layers.append(lay("error", [slash], op, o=anim([(0, 100), (60, 50), (op, 100)], SMOOTH)))
    lens = g([ellipse(70), st(12)])
    layers.append(lay("primary", [lens], op))
    body = g([rect(220, 150, 30), fl()])
    bump = g([rect(70, 30, 10), fl()], group_tr(p=static([-50, -88])))
    layers.append(lay("surface", [body, bump], op))
    return comp("scanner_unavailable", op, layers)


def handoff_failed():
    op = 90
    layers = []
    x = [g([path([[-30, -30], [30, 30]]), trim([(18, 0), (34, 100)]), st(14)]),
         g([path([[30, -30], [-30, 30]]), trim([(26, 0), (42, 100)]), st(14)])]
    shake = anim([(42, [C, C, 0]), (48, [C - 12, C, 0]), (54, [C + 12, C, 0]), (60, [C - 6, C, 0]), (66, [C, C, 0])], LINEAR)
    layers.append(lay("onprimary", x, op, p=shake))
    layers.append(lay("error", [g([ellipse(160), fl()])], op, p=shake, s=anim([(0, [0, 0, 100]), (20, [100, 100, 100])], OVERSHOOT)))
    return comp("handoff_failed", op, layers)


def curve(points, ins, outs):
    """A closed bezier path; ins and outs are tangents relative to each point."""
    return {"ty": "sh", "nm": "path", "ks": static({"c": True, "v": points, "i": ins, "o": outs})}


def streak():
    # A living flame: every visible track ends on its first value so the loop never jumps, and the
    # half-way frame (the reduced-motion pose) is a full, tall flame.
    op = 120
    base = pos(C, C + 124)
    beats = (0, 30, 60, 90, op)

    def sway(*angles):
        return anim(list(zip(beats, angles)), SMOOTH)

    def breathe(*sizes):
        return anim([(t, [w, h, 100]) for t, (w, h) in zip(beats, sizes)], SMOOTH)

    outer = curve(
        [[6, -262], [80, -94], [0, 0], [-82, -90], [-60, -180], [-30, -132]],
        [[-14, 48], [-6, -58], [56, 0], [0, 52], [-4, 30], [-12, -2]],
        [[10, 48], [4, 52], [-52, 0], [0, -36], [14, 28], [2, -64]],
    )
    tongue = curve(
        [[-4, -158], [46, -56], [0, -6], [-46, -56]],
        [[-6, 36], [-2, -32], [28, 0], [0, 32]],
        [[10, 36], [0, 32], [-28, 0], [2, -34]],
    )
    core = curve(
        [[2, -88], [26, -38], [0, -14], [-26, -38]],
        [[-4, 20], [0, -18], [18, 0], [0, 18]],
        [[6, 20], [0, 18], [-18, 0], [0, -20]],
    )

    layers = []
    embers = (
        ("reward", -78, -148, 2, 48, 26),
        ("primary", 74, -172, 36, 86, 22),
        ("reward", 28, -228, 68, 118, 18),
    )
    for role, dx, dy, t0, t1, size in embers:
        x, y = C + dx, C + 124 + dy
        layers.append(
            lay(
                role,
                [g([ellipse(size), fl()])],
                op,
                p=anim([(t0, [x, y, 0]), (t1, [x + dx * 0.3, y - 92, 0])]),
                o=anim([(t0, 0), (t0 + 8, 100), (t1 - 14, 90), (t1, 0)], LINEAR),
                s=anim([(t0, [100, 100, 100]), (t1, [35, 35, 100])], LINEAR),
            )
        )
    layers.append(
        lay("onprimary", [g([core, fl()])], op, p=base, r=sway(-5, 6, 0, 4, -5),
            s=breathe((96, 94), (114, 88), (100, 118), (116, 96), (96, 94)))
    )
    layers.append(
        lay("primary", [g([tongue, fl()])], op, p=base, r=sway(11, -11, 0, -8, 11),
            s=breathe((96, 96), (114, 86), (92, 116), (112, 88), (96, 96)))
    )
    layers.append(
        lay("reward", [g([outer, fl()])], op, p=base, r=sway(-8, 8, 0, 6, -8),
            s=breathe((98, 96), (108, 90), (92, 114), (106, 93), (98, 96)))
    )
    return comp("streak", op, layers)


SCENES = {
    "onboard_wallet": onboard_wallet,
    "onboard_scan": onboard_scan,
    "thinking": thinking,
    "milestone_unlocked": milestone_unlocked,
    "cap_reached": cap_reached,
    "fee_waived": fee_waived,
    "empty_wallet": empty_wallet,
    "empty_history": empty_history,
    "scanner_unavailable": scanner_unavailable,
    "handoff_failed": handoff_failed,
    "streak": streak,
}
