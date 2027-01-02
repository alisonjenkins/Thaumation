#!/usr/bin/env python3
"""The Lunar Mind, as a golem's head and as a block: clockwork under a glass dome. Writes the models and the pictures.
The wheels and the moon on the dial move, so the game draws them in Clockwork.java.
usage: dev/art/lunar_mind.py   (from the top of the repository)"""
import json
import math
import random
import struct
import zlib
from pathlib import Path

ASSETS = Path('src/main/resources/assets/thaumation')
# The top of a golem's head above the place its head is drawn from, in pixels.
HEAD_TOP = 5
# On a desk everything is twice as large and stands on a base this high.
DESK = 2
DESK_FOOT = 3
# What stands still, in the pixels of a golem's head: half its width, its bottom and top, and what it is made of.
STANDS = {
    'foot': (2.5, 0, 1, 'brass'),
    'glass': (2, 1, 4.25, 'lunar_glass'),
    'dome': (1.5, 4.25, 5.25, 'lunar_glass'),
    'cap': (1.6, 5.25, 5.75, 'brass'),
    'knob': (0.6, 5.75, 6.5, 'brass'),
}
LIT, MIDDLE, DIM = (244, 242, 226), (214, 210, 192), (184, 178, 160)
NIGHT, RIM, DARK_MOON = (22, 24, 48), (52, 40, 30), (44, 46, 72)


def face_mesh(corners, normal):
    places = [(0, 0), (1, 0), (1, 1), (0, 1)]
    return [round(v, 5) for corner, place in zip(corners, places) for v in (*corner, *place, *normal)]


def box_mesh(half, low, high):
    """Six faces, each four corners of position, texture place and normal."""
    h, y0, y1 = half / 16, (HEAD_TOP + low) / 16, (HEAD_TOP + high) / 16
    return [
        face_mesh([(-h, y0, h), (h, y0, h), (h, y1, h), (-h, y1, h)], (0, 0, 1)),
        face_mesh([(h, y0, -h), (-h, y0, -h), (-h, y1, -h), (h, y1, -h)], (0, 0, -1)),
        face_mesh([(h, y0, h), (h, y0, -h), (h, y1, -h), (h, y1, h)], (1, 0, 0)),
        face_mesh([(-h, y0, -h), (-h, y0, h), (-h, y1, h), (-h, y1, -h)], (-1, 0, 0)),
        face_mesh([(-h, y1, h), (h, y1, h), (h, y1, -h), (-h, y1, -h)], (0, 1, 0)),
        face_mesh([(-h, y0, -h), (h, y0, -h), (h, y0, h), (-h, y0, h)], (0, -1, 0)),
    ]


def head():
    parts = [{'name': name, 'texture_slot': f'thaumation:textures/block/{texture}.png',
              'attributes': ['position', 'uv', 'normal'], 'quads': box_mesh(half, low, high)}
             for name, (half, low, high, texture) in STANDS.items()]
    return {'format': 'thaumaturge_mesh', 'version': 1, 'parts': parts}


def box(a, b, texture, uv=None, faces='up down north south east west'):
    sides = {}
    for side in faces.split():
        w, h = (b[0] - a[0], b[2] - a[2]) if side in ('up', 'down') else (b[0] - a[0] if side in ('north', 'south') else b[2] - a[2], b[1] - a[1])
        sides[side] = {'texture': f'#{texture}', 'uv': uv or [0, 0, min(16, w), min(16, h)]}
        if side == 'down' and a[1] == 0:
            sides[side]['cullface'] = 'down'
    return {'from': a, 'to': b, 'faces': sides}


def desk():
    parts = [box([1, 0, 1], [15, 2.5, 15], 'wood'), box([2, 2.5, 2], [14, 3, 14], 'wood')]
    parts += [box([x, 0, z], [x + 3, 3.25, z + 3], 'brass') for x in (0.5, 12.5) for z in (0.5, 12.5)]
    for half, low, high, texture in STANDS.values():
        glass = texture == 'lunar_glass'
        parts.append(box([8 - half * DESK, DESK_FOOT + low * DESK, 8 - half * DESK],
                         [8 + half * DESK, DESK_FOOT + high * DESK, 8 + half * DESK],
                         'glass' if glass else 'brass', uv=[0, 0, 16, 16] if glass else None))
    return parts


def in_hand():
    """The same with its wheels and a full moon, which stand still on an item."""
    def at(x, y, z):
        return [round(8 + x * DESK, 2), round(DESK_FOOT + y * DESK, 2), round(8 + z * DESK, 2)]
    flat = 'north south'
    return [box(at(-1.15, 1.45, -1.3), at(1.15, 3.75, -0.9), 'brass'),
            box(at(-0.95, 1.65, -1.36), at(0.95, 3.55, -1.35), 'moon', [0, 0, 16, 16], 'north'),
            box(at(-1.95, 1.7, 0.1), at(0.85, 4.5, 0.15), 'wheel', [0, 0, 16, 16], flat),
            box(at(0.15, 1.2, 0.1), at(1.75, 2.8, 0.15), 'wheel', [0, 0, 16, 16], flat)] + desk()


def model(elements, **textures):
    return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout',
            'textures': {'particle': 'thaumation:block/brass', 'brass': 'thaumation:block/brass',
                         'glass': 'thaumation:block/lunar_glass', 'wood': 'thaumaturge:block/plank_greatwood', **textures},
            'elements': elements}


def noise(x, y):
    return random.Random(x * 31 + y * 57).random()


def moon(x, y, phase):
    """A square moon on a square night, 16 pixels wide. Its light goes and comes as in the sky: from full, the right side first."""
    if x in (0, 15) or y in (0, 15):
        return (*RIM, 255)
    column, row = x - 3, y - 3
    if not (0 <= column < 10 and 0 <= row < 10):
        return (*((190, 196, 230) if noise(x, y) > 0.93 else NIGHT), 255)
    waxing = phase > 4
    from_lit = 9 - column if waxing else column
    wide = {0: 10, 1: 8, 2: 5, 3: 2, 4: 0}[8 - phase if waxing else phase]
    # The edge of the light bends, outwards while it is more than half and inwards while it is less.
    bend = {8: 1, 2: -1}.get(wide, 0) * (1 if row in (0, 9) else 0)
    if from_lit >= wide - bend:
        edge = column in (0, 9) or row in (0, 9)
        return (*(tuple(c + 26 for c in DARK_MOON) if edge and phase == 4 else DARK_MOON), 255)
    n = noise(column + 40, row + 9)
    return (*(DIM if n > 0.82 or row == 9 else MIDDLE if n > 0.55 else LIT), 255)


def dial(x, y):
    """The eight moons, four to a row, in the order in which the sky shows them."""
    return moon(x % 16, y % 16, y // 16 * 4 + x // 16) if y < 32 else (0, 0, 0, 0)


def glass(x, y):
    """Only its edges and its gleam: whatever lies between is left out, so that the clockwork stays clear."""
    if x in (0, 15) or y in (0, 15):
        return (196, 226, 226, 255)
    gleam = x + y == 6 and 2 <= x <= 4 or x + y == 24 and x in (11, 12, 13)
    return (240, 252, 252, 255) if gleam else (0, 0, 0, 0)


def wheel(x, y):
    dx, dy = x - 7.5, y - 7.5
    far, angle = math.hypot(dx, dy), math.atan2(dy, dx)
    tooth = far < 8 and math.cos(angle * 9) > 0.1
    spoke = min(abs(dx), abs(dy)) < 1
    if tooth and far > 6 or 4.5 < far <= 6 or far <= 4.5 and spoke:
        k = 1.1 - 0.3 * (x + y) / 30
        return (round(214 * k), round(160 * k), round(72 * k), 255)
    return (0, 0, 0, 0)


def icon(x, y):
    """The head on a button: a dome with a moon in it."""
    brass, dark = (222, 170, 78, 255), (128, 92, 44, 255)
    if 13 <= y <= 14 and 3 <= x <= 12:
        return brass if y == 13 else dark
    if y == 1 and 7 <= x <= 8 or y in (2, 3) and 6 <= x <= 9:
        return brass if x < 9 else dark
    if 4 <= y <= 12 and 4 <= x <= 11:
        if x in (4, 11) or y == 4:
            return (196, 226, 226, 255)
        if 6 <= x <= 9 and 6 <= y <= 9:
            return (*(MIDDLE if x == 9 or y == 9 else LIT), 255)
        return (*(NIGHT if 5 <= x <= 10 and 5 <= y <= 10 else (150, 112, 62)), 255)
    return (0, 0, 0, 0)


def write_png(name, pixel, size=16):
    rows = b''.join(b'\0' + bytes(v for x in range(size) for v in pixel(x, y)) for y in range(size))

    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    (ASSETS / 'textures' / f'{name}.png').write_bytes(
        b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', size, size, 8, 6, 0, 0, 0))
        + chunk(b'IDAT', zlib.compress(rows)) + chunk(b'IEND', b''))


def write_json(name, data):
    (ASSETS / name).write_text(json.dumps(data, indent=1) + '\n')


if __name__ == '__main__':
    (ASSETS / 'models/mesh/golem_head_lunar.ttmesh').write_text(json.dumps(head(), separators=(',', ':')))
    write_json('models/block/lunar_mind.json', model(desk()))
    write_json('models/item/lunar_mind.json', model(in_hand(), moon='thaumation:block/lunar_dial', wheel='thaumation:block/lunar_wheel'))
    write_json('blockstates/lunar_mind.json', {'variants': {
        f'facing={side}': {'model': 'thaumation:block/lunar_mind', 'y': turn}
        for side, turn in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
    write_png('golem/head_lunar', icon)
    write_png('entity/lunar_dial', dial, 64)
    write_png('block/lunar_dial', lambda x, y: moon(x, y, 0))
    write_png('block/lunar_glass', glass)
    write_png('block/lunar_wheel', wheel)
