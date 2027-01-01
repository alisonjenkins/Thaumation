"""Original textures and models for the Eddy Heart and the Brass Mooring.
usage, from the repository root inside `nix develop`: python3 dev/art/blocks.py"""
import json, math, random, struct, zlib
from pathlib import Path

ASSETS = Path("src/main/resources/assets/thaumation")
SIZE = 16


def write_png(name, pixel):
    random.seed(name)
    rows = b"".join(
        b"\0" + b"".join(bytes(max(0, min(255, round(c))) for c in pixel(x, y)) for x in range(SIZE))
        for y in range(SIZE)
    )

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))

    path = ASSETS / "textures/block" / f"{name}.png"
    path.write_bytes(
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(rows, 9))
        + chunk(b"IEND", b"")
    )


def shade(colour, k, alpha=255):
    return (*(c * k for c in colour), alpha)


BRASS, WOOD, TEAL = (198, 148, 66), (92, 62, 84), (70, 196, 204)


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


def box(a, b, texture, faces="up down north south east west", uv=None, turn=None, shade_=True):
    sides = {}
    for f in faces.split():
        u, v = {"up": (0, 2), "down": (0, 2), "north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1)}[f]
        w, h = min(16, abs(b[u] - a[u])), min(16, abs(b[v] - a[v]))
        sides[f] = {"texture": f"#{texture}", "uv": uv or ([0, 0, 16, 16] if texture == "crystal" else [a[u] % 16, 0, a[u] % 16 + w, h] if a[u] % 16 + w <= 16 else [0, 0, w, h])}
        edge = {"up": (1, 16, b), "down": (1, 0, a), "north": (2, 0, a), "south": (2, 16, b), "east": (0, 16, b), "west": (0, 0, a)}[f]
        if edge[2][edge[0]] == edge[1]:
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


def brass_mooring(name="brass_mooring", essence=None, level=0):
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
    model(name, {"particle": "brass", "wood": "arcane_wood", "brass": "brass", "glass": "mooring_glass",
                 "crystal": "crystal", **({"essence": f"essence_{essence}"} if essence else {})}, parts, render_type="minecraft:translucent")


for texture, paint in {"brass": brass, "arcane_wood": wood, "crystal": crystal, "mooring_glass": glass,
                       "eddy_heart_top": heart, "essence_ordo": essence((214, 212, 236)),
                       "essence_vacuos": essence((92, 84, 112))}.items():
    write_png(texture, paint)
eddy_heart()
brass_mooring()
for kind in ("ordo", "vacuos"):
    for height in range(1, 5):
        brass_mooring(f"brass_mooring_{kind}_{height}", kind, height)
variants = {f"essence={kind},level={height}": {"model": "thaumation:block/brass_mooring" + (
    "" if kind == "none" or height == 0 else f"_{kind}_{height}")}
            for kind in ("none", "ordo", "vacuos") for height in range(5)}
(ASSETS / "blockstates/brass_mooring.json").write_text(json.dumps({"variants": variants}, indent=2) + "\n")
