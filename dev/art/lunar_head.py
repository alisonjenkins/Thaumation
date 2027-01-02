#!/usr/bin/env python3
"""The Lunar Mind: a pale crescent that stands on a brass foot on the golem's head. Writes its mesh and its icon.
usage: dev/art/lunar_head.py   (from the top of the repository)"""
import json
import struct
import zlib

ASSETS = 'src/main/resources/assets/thaumation/'
PX = 1 / 20
# Of the golem's head, where hats sit.
TOP = 0.3125
# Which squares of a 7 by 7 disc are left of the moon.
MOON = ['..###..', '.##....', '##.....', '##.....', '##.....', '.##....', '..###..']


def box(x0, y0, z0, x1, y1, z1):
    """Six faces, each four corners of position, texture place and normal."""
    faces = [
        ((0, 0, 1), [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)]),
        ((0, 0, -1), [(x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)]),
        ((1, 0, 0), [(x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1)]),
        ((-1, 0, 0), [(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)]),
        ((0, 1, 0), [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)]),
        ((0, -1, 0), [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)]),
    ]
    places = [(0.25, 0.25), (0.75, 0.25), (0.75, 0.75), (0.25, 0.75)]
    return [[round(v, 5) for corner, place in zip(corners, places) for v in (*corner, *place, *normal)]
            for normal, corners in faces]


def part(name, texture, quads):
    return {'name': name, 'texture_slot': texture, 'attributes': ['position', 'uv', 'normal'], 'quads': quads}


def mesh():
    foot = box(-3.5 * PX, TOP, -2 * PX, 3.5 * PX, TOP + 1.5 * PX, 2 * PX)
    low = TOP + 1.5 * PX
    moon = [face for row, line in enumerate(MOON) for column, mark in enumerate(line) if mark == '#'
            for face in box((column - 3.5) * PX, low + (6 - row) * PX, -PX, (column - 2.5) * PX, low + (7 - row) * PX, PX)]
    return {'format': 'thaumaturge_mesh', 'version': 1, 'parts': [
        part('foot', 'thaumation:textures/block/brass.png', foot),
        part('moon', 'minecraft:textures/block/quartz_block_side.png', moon)]}


def icon():
    def pixel(x, y):
        row, column = (y - 1) // 2, (x - 1) // 2
        if 0 <= row < 7 and 0 <= column < 7 and MOON[row][column] == '#':
            return (232, 228, 214, 255) if x % 2 else (206, 202, 190, 255)
        return (150, 112, 52, 255) if 0 < x < 15 and 0 < y < 15 else (92, 64, 30, 255)
    rows = b''.join(b'\0' + bytes(v for x in range(16) for v in pixel(x, y)) for y in range(16))

    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    return (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 16, 16, 8, 6, 0, 0, 0))
            + chunk(b'IDAT', zlib.compress(rows)) + chunk(b'IEND', b''))


if __name__ == '__main__':
    with open(ASSETS + 'models/mesh/golem_head_lunar.ttmesh', 'w') as out:
        json.dump(mesh(), out, separators=(',', ':'))
    with open(ASSETS + 'textures/golem/head_lunar.png', 'wb') as out:
        out.write(icon())
