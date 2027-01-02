"""Original textures and models for the blocks. The Engine's moving parts are drawn by EngineRenderer.
usage, from the repository root inside `nix develop`: python3 dev/art/blocks.py"""
import json, math, random, struct, zlib
from pathlib import Path

ASSETS = Path("src/main/resources/assets/thaumation")
SIZE = 16


def write_png(name, pixel, size=SIZE, folder="block"):
    random.seed(name)
    rows = b"".join(
        b"\0" + b"".join(bytes(max(0, min(255, round(c))) for c in pixel(x, y)) for x in range(size))
        for y in range(size)
    )

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))

    path = ASSETS / "textures" / folder / f"{name}.png"
    path.parent.mkdir(exist_ok=True)
    path.write_bytes(
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(rows, 9))
        + chunk(b"IEND", b"")
    )


def shade(colour, k, alpha=255):
    return (*(c * k for c in colour), alpha)


BRASS, WOOD, TEAL = (198, 148, 66), (92, 62, 84), (70, 196, 204)
OLD_BRASS, STONE = (150, 112, 62), (100, 118, 110)


def brass(x, y):
    """A hammered plate: lit top and left edges, dark bottom and right ones."""
    k = 0.92 + 0.10 * math.sin(x * 1.7 + y * 0.9) * math.sin(y * 1.3 - x * 0.4) + random.uniform(-0.05, 0.05)
    if x == 0 or y == 0:
        k = 1.25
    if x == 15 or y == 15:
        k = 0.62
    return shade(BRASS, k)


def wood(x, y):
    """Four boards with grain along them."""
    k = 1.0 + 0.10 * math.sin(x * 0.55 + (y // 4) * 2.1) + random.uniform(-0.09, 0.09)
    if y % 4 == 3:
        k = 0.55
    if x == (5 + (y // 4) * 7) % 16:
        k *= 0.72
    return shade(WOOD, k)


def crystal(x, y):
    """Facets split down the middle, brighter towards the tip."""
    k = (1.15 if x < 8 else 0.85) + 0.25 * (1 - y / 15) + (0.25 if (x + y) % 7 == 0 else 0)
    return shade(TEAL, k)


def glass(x, y):
    edge = x in (0, 15) or y in (0, 15)
    return (206, 236, 232, 190) if edge else (206, 236, 232, 70 if (x + y) % 9 == 2 else 26)


def old_brass(x, y):
    """Brass left to darken, with worn edges."""
    k = 0.9 + 0.12 * math.sin(x * 0.9 - y * 1.4) + random.uniform(-0.07, 0.07)
    if x in (0, 15) or y in (0, 15):
        k = 1.15 if x == 0 or y == 0 else 0.68
    return shade(OLD_BRASS, k)


def engine_stone(x, y):
    """Dressed stone: two courses of blocks with a chiselled edge."""
    k = 0.96 + 0.06 * math.sin(x * 1.1 + y * 0.7) + random.uniform(-0.07, 0.07)
    if y % 8 == 7 or x == (3 if y < 8 else 11):
        k = 0.66
    elif y % 8 == 0:
        k *= 1.14
    return shade(STONE, k)


def engine_window(x, y):
    """Smoked glass, for the wheels to turn in front of."""
    return shade((46, 38, 44), 0.9 + 0.25 * (1 - (x + y) / 30) + random.uniform(-0.05, 0.05))


def grain(k):
    """Hammered metal for the moving parts, which is tinted when they are drawn."""
    return lambda x, y: shade((255, 255, 255), 0.88 + 0.06 * math.sin(x * k) + random.uniform(-0.05, 0.05))


def leaf_glass(x, y):
    """Clear glass with two bright veins that meet at the tip."""
    vein = abs(abs(x - 7.5) - 5.5 * math.sin((y + 0.5) * math.pi / 16)) < 0.8
    streak = (x + y) % 11 == 3
    return (255, 255, 255, 215 if vein else 150 if streak else 104)


def swirl(x, y):
    k = math.sin((x + 0.5) * math.pi / 8 + 2 * math.sin((y + 0.5) * math.pi / 8)) * math.sin((y + 0.5) * math.pi / 8 + 1)
    return shade((255, 255, 255), 0.76 + 0.24 * k)


def runes():
    """A row of invented letters, each a stem with a few strokes and dots."""
    random.seed("runes")
    lit = set()
    for letter in range(8):
        left = letter * 8 + 1
        stem = left + random.choice((1, 2, 3))
        lit |= {(stem, y) for y in range(3, 13)}
        for _ in range(3):
            y, way, run = random.randrange(3, 12), random.choice((-1, 0, 1)), random.randrange(2, 5)
            side = 1 if stem < left + 3 else random.choice((-1, 1))
            lit |= {(stem + side * i, max(2, min(13, y + way * i))) for i in range(run)}
        if random.random() < 0.5:
            lit.add((left + 5, random.choice((3, 12))))
    return lit


LETTERS = runes()
ENGINE_TILES = {(0, 0): grain(0.6), (1, 0): leaf_glass, (2, 0): swirl}


def runed_brass(x, y):
    """Brass that thaumium has gone into, with letters that shine faintly out of it."""
    k = brass(x, y)[0] / BRASS[0]
    if (x, y) in LETTERS:
        return shade((206, 178, 246), 1)
    return shade((122, 92, 128), k)


def engine_parts(x, y):
    """Tiles of 16: metal, glass and essence in the first row, and letters along the second."""
    if y < 16:
        tile = ENGINE_TILES.get((x // 16, 0))
        return tile(x % 16, y) if tile else (0, 0, 0, 0)
    if y < 32:
        return (255, 255, 255, 255 if (x, y - 16) in LETTERS else 0)
    return (0, 0, 0, 0)


def glow(x, y):
    d = max(0, 1 - math.hypot(x - 15.5, y - 15.5) / 15.5)
    return shade((255, 255, 255), d * d)


def essence(colour):
    """Slow bands of light and dark, as if it were turning."""
    return lambda x, y: shade(colour, 1 + 0.14 * math.sin((x + 2 * y) * math.pi / 8) + random.uniform(-0.03, 0.03), 225)


def heart(x, y):
    """A brass ring around a spiral cut into dark wood."""
    dx, dy = x - 7.5, y - 7.5
    r, a = math.hypot(dx, dy), math.atan2(dy, dx)
    if r > 7.6:
        return shade(WOOD, 0.9 + random.uniform(-0.1, 0.1))
    if r > 6.0:
        return shade(BRASS, 1.2 if dx + dy < 0 else 0.75)
    if r < 1.2:
        return (236, 255, 250, 255)
    arm = math.cos(2 * a + math.log(r + 1) * 5)
    return shade(TEAL, 0.25 + 0.75 * max(0, arm) * (1.2 - r / 8))


def box(a, b, texture, faces="up down north south east west", uv=None, turn=None, shade_=True, cull=True):
    sides = {}
    for f in faces.split():
        u, v = {"up": (0, 2), "down": (0, 2), "north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1)}[f]
        w, h = min(16, abs(b[u] - a[u])), min(16, abs(b[v] - a[v]))
        sides[f] = {"texture": f"#{texture}", "uv": uv or ([0, 0, 16, 16] if texture == "crystal" else [a[u] % 16, 0, a[u] % 16 + w, h] if a[u] % 16 + w <= 16 else [0, 0, w, h])}
        edge = {"up": (1, 16, b), "down": (1, 0, a), "north": (2, 0, a), "south": (2, 16, b), "east": (0, 16, b), "west": (0, 0, a)}[f]
        if cull and edge[2][edge[0]] == edge[1]:
            sides[f]["cullface"] = f
    out = {"from": a, "to": b, "faces": sides}
    if turn:
        out["rotation"] = {"origin": turn[0], "axis": turn[1], "angle": turn[2]}
    if not shade_:
        out["shade"] = False
    return out


def model(name, textures, elements, **more):
    path = ASSETS / "models/block" / f"{name}.json"
    data = {"parent": "minecraft:block/block", **more,
            "textures": {k: v if v.startswith("#") else f"thaumation:block/{v}" for k, v in textures.items()}}
    body = json.dumps(data, indent=2)[:-2]
    lines = ",\n".join("    " + json.dumps(e) for e in elements)
    path.write_text(f'{body},\n  "elements": [\n{lines}\n  ]\n}}\n')


def eddy_heart():
    parts = [
        box([0, 0, 0], [16, 2, 16], "wood"),
        box([1, 2, 1], [15, 4, 15], "brass", "north south east west"),
        box([1, 2, 1], [15, 4, 15], "heart", "up", uv=[0, 0, 16, 16]),
    ]
    for x in (0, 13):
        for z in (0, 13):
            parts.append(box([x, 2, z], [x + 3, 5, z + 3], "brass"))
            c = [x + 1.5, 5, z + 1.5]
            parts.append(box([x + 0.75, 5, z + 0.75], [x + 2.25, 8, z + 2.25], "crystal", "up north south east west",
                             turn=(c, "y", 45), shade_=False))
    model("eddy_heart", {"particle": "brass", "wood": "arcane_wood", "brass": "brass", "heart": "eddy_heart_top",
                         "crystal": "crystal"}, parts)


def quartered(half, y0, y1, texture):
    """A slab around the middle of the Engine, cut in four so that the texture keeps its size."""
    return [box([16 - half if west else 16, y0, 16 - half if north else 16],
                [16 if west else 16 + half, y1, 16 if north else 16 + half], texture, cull=False,
                faces=f"up down {'north' if north else 'south'} {'west' if west else 'east'}")
            for west in (True, False) for north in (True, False)]


def octagon(apothem, y0, y1, texture, faces="up north south east west"):
    """Four crossed boxes, each a little lower than the last so that their tops never fight."""
    side = round(apothem * math.tan(math.pi / 8), 2)
    parts = []
    for i, (x, z, angle) in enumerate(((apothem, side, 0), (side, apothem, 0), (apothem, side, 45), (side, apothem, 45))):
        ends = "east west" if x > z else "north south"
        kept = " ".join(f for f in faces.split() if f in ("up", "down") or f in ends)
        parts.append(box([round(16 - x, 2), y0, round(16 - z, 2)], [round(16 + x, 2), round(y1 - 0.04 * i, 2), round(16 + z, 2)],
                         texture, kept, turn=([16, 0, 16], "y", angle) if angle else None, cull=False))
    return parts


def around(x0, x1, y0, y1, width, texture):
    """One upright on each of the octagon's eight corners."""
    parts = []
    for angle in (-22.5, 22.5):
        for a, b in (([16 + x0, y0, 16 - width], [16 + x1, y1, 16 + width]), ([16 - x1, y0, 16 - width], [16 - x0, y1, 16 + width]),
                     ([16 - width, y0, 16 + x0], [16 + width, y1, 16 + x1]), ([16 - width, y0, 16 - x1], [16 + width, y1, 16 - x0])):
            parts.append(box(a, b, texture, turn=([16, 0, 16], "y", angle), cull=False))
    return parts


def engine_base():
    """What never moves. Sixteen to a block, with the middle of the Engine at 16, 16."""
    parts = quartered(15.5, 0, 2.25, "stone") + quartered(14.7, 2.25, 4.2, "stone")
    for x in (0.5, 29.25):
        for z in (0.5, 29.25):
            parts.append(box([x, 0, z], [x + 2.25, 4.8, z + 2.25], "brass", cull=False))
    parts += octagon(11.2, 4.2, 12, "wood", "north south east west")
    parts += octagon(11.7, 4.2, 5.2, "brass") + octagon(11.5, 11.4, 12.4, "brass") + octagon(10.2, 12.4, 13.9, "old")
    parts += around(11.4, 12.5, 5.2, 11.4, 0.4, "brass")
    for z0, z1, face in ((27.2, 27.5, "south"), (4.5, 4.8, "north")):
        parts.append(box([12.2, 5.7, z0], [19.8, 10.6, z1], "window", f"{face} up down east west", uv=[0, 0, 16, 10], cull=False))
    for z in (8, 24):
        for x0, x1, rim0, rim1 in ((0.6, 9, 0, 1.4), (23, 31.4, 30.6, 32)):
            parts.append(box([x0, 6.2, z - 1.8], [x1, 9.8, z + 1.8], "old", cull=False))
            parts.append(box([rim0, 5.2, z - 2.8], [rim1, 10.8, z + 2.8], "brass", cull=False))
    for z, turn in ((29, 45), (3, -45)):
        x = 3
        parts.append(box([x - 2.4, 4.2, z - 2.4], [x + 2.4, 5, z + 2.4], "brass", cull=False))
        parts.append(box([x - 2.1, 12, z - 2.1], [x + 2.1, 12.9, z + 2.1], "brass", cull=False))
        parts.append(box([x - 0.5, 12.9, z - 0.5], [x + 0.5, 14.6, z + 0.5], "old", cull=False))
        parts.append(box([x - 0.5, 14.4, z - 0.5], [x + 8.5, 15.2, z + 0.5], "old", turn=([x, 14, z], "y", turn), cull=False))
    parts.append(box([27, 4.2, 27], [31, 5.5, 31], "brass", cull=False))
    parts.append(box([28.7, 5.5, 28.7], [29.3, 14.5, 29.3], "old", cull=False))
    parts.append(box([28.4, 14.5, 28.4], [29.6, 15.7, 29.6], "brass", cull=False))
    return parts


ENGINE_TEXTURES = {"particle": "brass", "stone": "engine_stone", "wood": "arcane_wood", "brass": "brass", "old": "old_brass",
                   "window": "engine_window"}


def essentia_engine():
    model("essentia_engine", ENGINE_TEXTURES, engine_base())
    folded = octagon(7.5, 13.9, 15.2, "brass")
    for angle in (0, 45):
        for a, b in (([21, 15, 14.5], [22, 27, 17.5]), ([10, 15, 14.5], [11, 27, 17.5]), ([14.5, 15, 21], [17.5, 27, 22]), ([14.5, 15, 10], [17.5, 27, 11])):
            folded.append(box(a, b, "brass" if angle else "old", turn=([16, 0, 16], "y", angle) if angle else None, cull=False))
    folded.append(box([13.5, 20, 13.5], [18.5, 25, 18.5], "crystal", "up north south east west", shade_=False))
    view = {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.31, 0.31, 0.31]}
    hand = {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.19, 0.19, 0.19]}
    first = {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.2, 0.2, 0.2]}
    # Items turn about the middle of one block, so move the two blocks' middle there.
    model("essentia_engine_item", {**ENGINE_TEXTURES, "crystal": "crystal"}, [moved(part) for part in engine_base() + folded],
          display={"gui": view, "ground": {"translation": [0, 3, 0], "scale": [0.13, 0.13, 0.13]}, "fixed": {"scale": [0.25, 0.25, 0.25]},
                   "thirdperson_righthand": hand, "firstperson_righthand": first, "firstperson_lefthand": first})
    (ASSETS / "blockstates/essentia_engine.json").write_text('{ "variants": { "": { "model": "thaumation:block/essentia_engine" } } }\n')
    (ASSETS / "models/item/essentia_engine.json").write_text('{ "parent": "thaumation:block/essentia_engine_item" }\n')


def moved(part, down=5):
    """From the middle of the Engine to the middle of a single block."""
    def shift(at):
        return [round(at[0] - 8, 2), round(at[1] - down, 2), round(at[2] - 8, 2)]

    out = {**part, "from": shift(part["from"]), "to": shift(part["to"])}
    if "rotation" in out:
        out["rotation"] = {**out["rotation"], "origin": shift(out["rotation"]["origin"])}
    return out


def mooring(name="brass_mooring", essence=None, level=0, metal="brass"):
    """Brass as it comes from the workbench, or dark with runes cut into it after an infusion."""
    parts = [
        box([2, 0, 2], [14, 2, 14], "wood"),
        box([4, 2, 4], [12, 3, 12], "brass"),
        box([4.5, 3, 4.5], [11.5, 11, 11.5], "glass", "north south east west", uv=[0, 0, 16, 16]),
        box([4, 11, 4], [12, 12, 12], "brass"),
        box([6, 12, 6], [10, 13, 10], "brass"),
        box([7, 13, 7], [9, 16, 9], "crystal", "up north south east west", turn=([8, 13, 8], "y", 45), shade_=False),
    ]
    if essence:
        parts.append(box([5, 3, 5], [11, 3 + 2 * level - 0.1, 11], "essence", "up north south east west"))
    for x in (3.5, 11):
        for z in (3.5, 11):
            parts.append(box([x, 2, z], [x + 1.5, 12.5, z + 1.5], "brass"))
    model(name, {"particle": metal, "wood": "arcane_wood", "brass": metal, "glass": "mooring_glass",
                 "crystal": "crystal", **({"essence": f"essence_{essence}"} if essence else {})}, parts, render_type="minecraft:translucent")


def ring(inner, outer, y0, y1, texture):
    """The eight sides of a hollow octagon, as thick as the difference."""
    half = round(outer * math.tan(math.pi / 8), 2)
    parts = []
    for angle in (0, 45):
        low = 0.03 if angle else 0
        for a, b in (([16 + inner, y0, 16 - half], [16 + outer, y1 - low, 16 + half]), ([16 - outer, y0, 16 - half], [16 - inner, y1 - low, 16 + half]),
                     ([16 - half, y0, 16 + inner], [16 + half, y1 - low, 16 + outer]), ([16 - half, y0, 16 - outer], [16 + half, y1 - low, 16 - inner])):
            parts.append(box(a, b, texture, turn=([16, 0, 16], "y", angle) if angle else None, cull=False))
    return parts


def breath(x, y):
    """Three arms of pale air that wind towards the middle and thin out."""
    r, a = math.hypot(x - 15.5, y - 15.5) / 16, math.atan2(y - 15.5, x - 15.5)
    arm = max(0, math.cos(3 * a + 7 * r)) ** 3
    return shade((206, 236, 232), 1, 190 * arm * max(0, 1 - r) ** 0.6 * min(1, 4 * r))


def air(x, y):
    """A ribbon that thins out to its ends and edges over the upper half, and a mote below it."""
    if y < 32:
        along, across = (x + 0.5) / 64, abs(y - 15.5) / 16
        wisps = 0.8 + 0.2 * math.sin(along * 19 + across * 3)
        return shade((255, 255, 255), 1, 235 * (1 - across ** 1.5) * math.sin(along * math.pi) ** 0.8 * wisps)
    d = max(0, 1 - math.hypot(x - 15.5, y - 47.5) / 15)
    return shade((255, 255, 255), 1, 255 * min(1, 1.8 * d * d))


def stream(x, y):
    """Three rows that repeat from left to right: a soft band with streaks of light, a thin bright ribbon, and a speck."""
    turn = (x + 0.5) / 64 * 2 * math.pi
    if y < 32:
        across = abs(y - 15.5) / 15.5
        flow = math.sin(2 * turn + 5 * across) * 0.5 + math.sin(3 * turn - y * 0.5) * 0.3 + math.sin(turn + y * 0.3) * 0.2
        return shade((255, 255, 255), 1, 210 * max(0, 1 - across) ** 1.4 * (0.72 + 0.28 * flow))
    if y < 48:
        across = abs(y - 39.5) / 7
        return shade((255, 255, 255), 1, 255 * max(0, 1 - across) ** 0.8 * (0.8 + 0.2 * math.sin(2 * turn)))
    d = max(0, 1 - math.hypot(x - 7.5, y - 55.5) / 7.5)
    return shade((255, 255, 255), 1, 255 * min(1, 1.6 * d * d))


def zephyr():
    parts = [moved(part) for part in (
        octagon(2.5, 5, 6, "old", "up down north south east west") + octagon(4.5, 6, 7, "old", "up down north south east west")
        + ring(3.8, 5, 7, 8.5, "brass") + ring(4.8, 6, 8.3, 9.5, "brass"))]
    textures = {"particle": "brass", "brass": "brass", "old": "old_brass"}
    model("zephyr", textures, parts)
    for size, y in ((4.8, 4.2), (3, 6), (1.8, 7.6)):
        parts.append(box([8 - size, y, 8 - size], [8 + size, y, 8 + size], "breath", "up down", uv=[0, 0, 16, 16], shade_=False))
    model("zephyr_item", {**textures, "breath": "breath"}, parts, render_type="minecraft:translucent")


def segment(px, py, ax, ay, bx, by):
    t = max(0, min(1, ((px - ax) * (bx - ax) + (py - ay) * (by - ay)) / ((bx - ax) ** 2 + (by - ay) ** 2)))
    return math.hypot(px - ax - t * (bx - ax), py - ay - t * (by - ay))


def rune_ring(x, y):
    """Twelve letters that stand around a circle, between two thin lines."""
    dx, dy = (x - 63.5) / 64, (y - 63.5) / 64
    r = math.hypot(dx, dy)
    line = max(0, 1 - abs(r - 0.96) / 0.03, 1 - abs(r - 0.57) / 0.03)
    turn = (math.atan2(dy, dx) / (2 * math.pi) % 1) * 12
    column, row = int(turn) % 8 * 8 + int(turn % 1 * 11) - 1, int((0.94 - r) / 0.35 * 16)
    letter = 0 <= turn % 1 * 11 - 1 < 8 and 0 <= row < 16 and (column, row) in LETTERS
    return (255, 255, 255, 255 * max(line, 0.9 * letter))


def rune(x, y):
    """Eight letters in a row, each alone on its tile."""
    return (255, 255, 255, 255 * ((x, y) in LETTERS))


def closing_ring(x, y):
    """A thin bright circle with a soft edge inwards."""
    r = math.hypot(x - 63.5, y - 63.5) / 64
    return (255, 255, 255, 255 * max(0, 1 - abs(r - 0.93) / 0.045, 0.4 * (1 - (0.93 - r) / 0.25) if r < 0.93 else 0))


def void(x, y):
    """A black ball, a thin rim of violet around it and a shadow that thins out."""
    r = math.hypot(x - 63.5, y - 63.5) / 64
    rim = max(0, 1 - abs(r - 0.56) / 0.05) ** 2
    dark = 1 if r < 0.52 else max(0, 0.75 * (1 - (r - 0.52) / 0.46)) ** 1.5
    return (150 * rim, 105 * rim, 215 * rim, 255 * max(dark, 0.8 * rim))


SIGILS = {
    "draw": ((95, 224, 214), [(64, 92, 64, 36), (44, 56, 64, 34), (64, 34, 84, 56), (42, 94, 86, 94)], []),
    "keep": ((255, 194, 74), [(40, 42, 40, 90), (40, 90, 88, 90), (88, 90, 88, 42)], [(40, 64, 88, 64), (52, 76, 76, 76)]),
    "welcome": ((166, 221, 79), [(64, 32, 64, 74), (44, 56, 64, 78), (64, 78, 84, 56), (38, 74, 38, 94), (38, 94, 90, 94), (90, 94, 90, 74)], []),
    "offer": ((196, 140, 255), [(36, 70, 48, 92), (48, 92, 80, 92), (80, 92, 92, 70)],
              [(64, 34, 78, 52), (78, 52, 64, 70), (64, 70, 50, 52), (50, 52, 64, 34)]),
    "make": ((255, 122, 82), [(38, 60, 90, 60), (64, 60, 64, 90), (46, 92, 82, 92)],
             [(64, 32, 64, 48), (44, 38, 53, 50), (84, 38, 75, 50)]),
}


def sign(strokes, thin, size, rings):
    """How strongly each pixel of a Sigil shines, drawn on a field of 128."""
    def ink(x, y):
        px, py = (x + 0.5) * 128 / size, (y + 0.5) * 128 / size
        r = math.hypot(px - 64, py - 64)
        lines = [segment(px, py, *s) - 4 for s in strokes] + [segment(px, py, *s) - 2.5 for s in thin]
        if rings:
            lines += [abs(r - 56) - 3.5, abs(r - 46) - 1.5]
        d = min(lines)
        return max(max(0, min(1, 0.5 - d * size / 128)), 0.35 * max(0, 1 - max(0, d) / 9) ** 2)
    return ink


def sigil_light(kind):
    """White, so that the renderer can colour it."""
    ink = sign(*SIGILS[kind][1:], 64, True)
    return lambda x, y: (255, 255, 255, 255 * ink(x, y))


def sigil_item(kind):
    """A wooden wafer in a brass hoop, with the sign burning in it."""
    colour, strokes, thin = SIGILS[kind]
    ink = sign(strokes, thin, 32, False)

    def paint(x, y):
        dx, dy = x - 15.5, y - 15.5
        r = math.hypot(dx, dy)
        if r > 15.2:
            return (0, 0, 0, 0)
        if r > 12.4:
            return shade(BRASS, (1.28 if dx + dy < -4 else 0.68 if dx + dy > 6 else 0.95) + random.uniform(-0.05, 0.05))
        k = ink(x, y)
        ground = shade(WOOD, (0.55 if r > 11.3 else 0.8) + random.uniform(-0.08, 0.08))
        return (*(g * (1 - k) + c * k for g, c in zip(ground, colour)), 255)
    return paint


def upright(part):
    """The same part with its height and depth changed over."""
    flip = {"up": "south", "south": "up", "down": "north", "north": "down"}
    swap = lambda c: [c[0], c[2], c[1]]
    out = {**part, "from": swap(part["from"]), "to": swap(part["to"]), "faces": {flip.get(f, f): v for f, v in part["faces"].items()}}
    if "rotation" in part:
        out["rotation"] = {**part["rotation"], "origin": swap(part["rotation"]["origin"]), "axis": "z"}
    return out


def stream_ring():
    """Only for the hand: in the world its hoops turn, and StreamRenderer draws them."""
    flat = [moved(part) for part in ring(6.6, 7.9, 7.3, 8.7, "brass")]
    inner = [moved(part) for part in ring(5.2, 6.1, 7.5, 8.5, "old")]
    light = [moved(part) for part in ring(5.9, 6.3, 7.8, 8.2, "light")]
    model("stream_ring_item", {"particle": "brass", "brass": "brass", "old": "old_brass", "light": "crystal"},
          [upright(part) for part in flat + light] + inner)
    model("stream_ring", {"particle": "brass"}, [])


def funnel(y):
    """A brass mouth, wider in steps, that is four high with its rim."""
    steps = [(1.3, 2.6, 0), (2.2, 3.5, 0.9), (3.1, 4.4, 1.8)]
    parts = octagon(1.5, y, y + 0.4, "old", "up")
    for inner, outer, up in steps:
        parts += ring(inner, outer, y + up, y + up + 1, "brass")
    return parts + ring(3.9, 5.3, y + 2.7, y + 4, "brass")


def spout():
    textures = {"particle": "brass", "brass": "brass", "old": "old_brass"}
    sides = "up down north south east west"
    beside = [moved(part, down=0) for part in (
        octagon(3.4, 0, 0.9, "brass") + octagon(2.1, 0.9, 1.6, "old") + octagon(2.5, 8.6, 9.5, "old", sides)
        + octagon(2.5, 11.2, 12, "old", sides) + funnel(12))]
    beside += [box([7.1, 1.6, 7.1], [8.9, 5, 8.9], "old", "north south east west"),
               box([6.1, 5, 6.1], [9.9, 8.6, 9.9], "brass"),
               box([6.3, 5.2, 0.9], [9.7, 8.4, 6.1], "brass", "up down east west"),
               box([5.7, 4.6, 3], [10.3, 9, 4], "old"),
               box([4.6, 3.5, 0], [11.4, 10.1, 1], "brass", cull=False),
               box([5.6, 4.5, -1], [10.4, 9.1, 0], "old", "up down east west", cull=False)]
    model("spout", textures, beside)
    above = [moved(part, down=0) for part in (
        ring(4.3, 5.7, 0, 1.2, "brass") + octagon(3.6, 0, 1.6, "old") + octagon(2.7, 1.6, 3.4, "brass") + octagon(2.1, 3.4, 5.6, "brass")
        + octagon(2.6, 5.6, 6.5, "old", sides) + octagon(2.6, 9.6, 10.5, "old", sides)
        + octagon(1.5, 9.4, 11.8, "old") + funnel(11.6))]
    for x in (3.6, 11.4):
        for z in (3.6, 11.4):
            above.append(box([x, 1.2, z], [x + 1, 14.6, z + 1], "old", cull=False))
    model("spout_above", textures, above)
    turns = {"north": 0, "east": 90, "south": 180, "west": 270}
    variants = {f"facing={side}": {"model": "thaumation:block/spout", **({"y": turn} if turn else {})} for side, turn in turns.items()}
    variants["facing=down"] = {"model": "thaumation:block/spout_above"}
    write_json("blockstates/spout", {"variants": variants})


def bricks(one, other, mortar):
    """Two bricks to a course and four courses, each half a brick further along."""
    def paint(x, y):
        course, along = y // 4, (x + 4 * (y // 4 % 2)) % 16
        if y % 4 == 3 or along % 8 == 7:
            return shade(mortar, random.uniform(0.94, 1.04))
        colour = one if (course * 5 + along // 8 * 3) % 4 < 2 else other
        return shade(colour, (1.1 if y % 4 == 0 else 1) * random.uniform(0.95, 1.04))

    return paint


oven_clay = bricks((201, 138, 92), (185, 119, 76), (138, 86, 56))
oven_stone = bricks((143, 138, 128), (127, 122, 114), (91, 86, 80))


def chimney_clay(x, y):
    """Turned on a wheel, so its marks run around it."""
    return shade((169, 104, 63), 0.97 + 0.06 * math.sin(y * 1.9) + random.uniform(-0.03, 0.03))


def throat(x, y):
    """From bright at the back of the mouth to dark at its front."""
    k = (1 - (y + 0.5) / 16) ** 1.5
    return shade((255, 255, 255), 0.07 + 0.75 * k + random.uniform(-0.03, 0.03) * k)


def fire_bed(x, y):
    """Coals along the foot, and their light fading up the back of the vault."""
    if y >= 12 - (x * 7 % 5 == 0):
        return shade((255, 255, 255), random.choice((0.35, 0.7, 0.95, 1)))
    return shade((255, 255, 255), 0.2 + 0.5 * (y / 12) ** 2 * (1 - abs(x - 7.5) / 12))


def shaft(x, y):
    return shade((255, 255, 255), max(0.15, 0.95 - math.hypot(x - 7.5, y - 7.5) / 9))


OVEN_TILES = {(0, 0): grain(0.6), (1, 0): oven_clay, (2, 0): oven_stone, (3, 0): chimney_clay, (0, 1): throat, (1, 1): fire_bed, (2, 1): shaft}


def oven_parts(x, y):
    tile = OVEN_TILES.get((x // 16, y // 16))
    return tile(x % 16, y % 16) if tile else (0, 0, 0, 0)


def oven_embers(x, y):
    return shade((255, 154, 60), 0.45 + 0.5 * fire_bed(x, y)[0] / 255)


def oven():
    """The item, three blocks made to fit two. The one in the world is drawn by OvenRenderer."""
    parts = quartered(16, 0, 9.5, "stone") + quartered(16, 9.5, 10.3, "brass")
    for half, y0, y1 in ((14.4, 10.3, 14.2), (13.2, 14.2, 17.8), (10.9, 17.8, 21.2), (7.4, 21.2, 24.2)):
        parts += octagon(half, y0, y1, "clay")
    parts += octagon(14.5, 12, 13, "brass") + octagon(3.9, 24.2, 30.6, "chimney") + octagon(4.3, 30.2, 31.2, "brass")
    parts.append(box([14, 31.3, 14], [18, 31.4, 18], "embers", "up", uv=[4, 10, 12, 16], shade_=False, cull=False))
    parts.append(box([11, 10.3, 0.9], [21, 18.4, 3.4], "embers", "north", uv=[0, 0, 16, 16], shade_=False, cull=False))
    for x in (8.6, 21):
        parts.append(box([x, 10.3, 0.3], [x + 2.4, 16, 4], "stone", cull=False))
    for x, y, angle in ((9.8, 16.6, 22.5), (20, 16.6, -22.5)):
        parts.append(box([x - 0.4, y - 0.8, 0.3], [x + 2.6, y + 2.6, 4], "stone", turn=([x + 1.1, y + 0.9, 2], "z", -angle), cull=False))
    parts.append(box([12, 18, 0.3], [20, 20.4, 4.4], "stone", cull=False))
    textures = {"particle": "oven_clay", "stone": "oven_stone", "clay": "oven_clay", "chimney": "oven_chimney", "brass": "brass", "embers": "oven_embers"}
    hand = {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.19, 0.19, 0.19]}
    first = {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.2, 0.2, 0.2]}
    model("oven_item", textures, [moved(part, 8) for part in parts],
          display={"gui": {"rotation": [30, 225, 0], "translation": [0, 0.5, 0], "scale": [0.31, 0.31, 0.31]},
                   "ground": {"translation": [0, 3, 0], "scale": [0.13, 0.13, 0.13]}, "fixed": {"scale": [0.25, 0.25, 0.25]},
                   "thirdperson_righthand": hand, "firstperson_righthand": first, "firstperson_lefthand": first})
    write_json("models/block/oven", {"textures": {"particle": "thaumation:block/oven_clay"}})
    write_json("models/item/oven", {"parent": "thaumation:block/oven_item"})


def write_json(name, data):
    (ASSETS / f"{name}.json").write_text(json.dumps(data, indent=2) + "\n")


for texture, paint in {"brass": brass, "runed_brass": runed_brass, "arcane_wood": wood, "crystal": crystal, "mooring_glass": glass,
                       "eddy_heart_top": heart, "old_brass": old_brass, "engine_stone": engine_stone, "engine_window": engine_window,
                       "oven_clay": oven_clay, "oven_stone": oven_stone, "oven_chimney": chimney_clay, "oven_embers": oven_embers,
                       "essence_ordo": essence((214, 212, 236)),
                       "essence_vacuos": essence((92, 84, 112))}.items():
    write_png(texture, paint)
write_png("essentia_engine", engine_parts, 64, "entity")
write_png("oven", oven_parts, 64, "entity")
write_png("engine_glow", glow, 32, "entity")
write_png("breath", breath, 32)
write_png("zephyr", air, 64, "entity")
write_png("stream", stream, 64, "entity")
eddy_heart()
essentia_engine()
oven()
zephyr()
stream_ring()
spout()
write_json("blockstates/stream_ring", {"variants": {"": {"model": "thaumation:block/stream_ring"}}})
write_json("models/item/stream_ring", {"parent": "thaumation:block/stream_ring_item"})
write_json("models/item/spout", {"parent": "thaumation:block/spout_above"})
write_png("rune_ring", rune_ring, 128, "entity")
write_png("void", void, 128, "entity")
write_png("runes", rune, 64, "entity")
write_png("closing_ring", closing_ring, 128, "entity")
for kind in SIGILS:
    write_png(f"sigil_{kind}", sigil_item(kind), 32, "item")
    write_png(f"sigil_{kind}", sigil_light(kind), 64, "entity")
    write_json(f"models/item/sigil_{kind}", {"parent": "minecraft:item/generated", "textures": {"layer0": f"thaumation:item/sigil_{kind}"}})
for name, metal in {"brass_mooring": "brass", "runed_mooring": "runed_brass"}.items():
    mooring(name, metal=metal)
    for kind in ("ordo", "vacuos"):
        for height in range(1, 5):
            mooring(f"{name}_{kind}_{height}", kind, height, metal)
    variants = {f"essence={kind},level={height}": {"model": f"thaumation:block/{name}" + (
        "" if kind == "none" or height == 0 else f"_{kind}_{height}")}
                for kind in ("none", "ordo", "vacuos") for height in range(5)}
    write_json(f"blockstates/{name}", {"variants": variants})
