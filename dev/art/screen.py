"""The original backgrounds of the screens: parchment in an arcane wood and brass frame.
usage, from the repository root with Pillow installed: python3 dev/art/screen.py"""
import math, random
from PIL import Image, ImageDraw

GUI = "src/main/resources/assets/thaumation/textures/gui/"
WOOD, BRASS, DARK_BRASS, LIGHT_BRASS = (74, 50, 68), (186, 138, 62), (112, 76, 34), (238, 204, 128)
STORED, CARRIED, SHOWN = (74, 92, 104), (168, 144, 108), (196, 172, 128)


def smooth(x, y):
    return math.sin(x / 17 + math.sin(y / 23) * 2) + math.sin(y / 13 + math.cos(x / 29) * 2)


class Screen:
    def __init__(self, seed, width, height):
        random.seed(seed)
        self.image = Image.new("RGBA", (256, 256))
        self.draw = draw = ImageDraw.Draw(self.image)
        for y in range(height):
            for x in range(width):
                edge = min(x, y, width - 1 - x, height - 1 - y)
                if edge < 4:
                    k = 1 + 0.10 * math.sin((x if y < 4 or y > height - 5 else y) / 3) + random.uniform(-0.06, 0.06)
                    colour = tuple(c * k for c in WOOD)
                else:
                    k = 0.97 + 0.02 * smooth(x, y) + random.uniform(-0.012, 0.012) - 0.16 * math.exp(-(edge - 4) / 5)
                    colour = tuple(c * k for c in (222, 201, 160))
                self.image.putpixel((x, y), (*(max(0, min(255, round(c))) for c in colour), 255))
        draw.rectangle([0, 0, width - 1, height - 1], outline=(38, 24, 36))
        draw.rectangle([4, 4, width - 5, height - 5], outline=DARK_BRASS)
        draw.rectangle([3, 3, width - 4, height - 4], outline=BRASS)
        for cx in (0, width - 9):
            for cy in (0, height - 9):
                draw.rectangle([cx, cy, cx + 8, cy + 8], fill=BRASS, outline=DARK_BRASS)
                draw.line([cx + 1, cy + 1, cx + 7, cy + 1], fill=LIGHT_BRASS)
                draw.rectangle([cx + 3, cy + 3, cx + 5, cy + 5], fill=(70, 196, 204), outline=(36, 110, 122))

    def well(self, x, y, w, h, fill):
        self.draw.rectangle([x, y, x + w - 1, y + h - 1], fill=fill)
        self.draw.line([x, y + h - 1, x, y, x + w - 1, y], fill=(92, 68, 46))
        self.draw.line([x + 1, y + h - 1, x + w - 1, y + h - 1, x + w - 1, y + 1], fill=(244, 230, 196))

    def slots(self, x, y, columns, rows, fill):
        for row in range(rows):
            for column in range(columns):
                self.well(x + column * 18 - 1, y + row * 18 - 1, 18, 18, fill)

    def search(self, rows):
        """The place to type in, and a bar beside the rows with its two thumbs, which are kept off to the right."""
        self.well(89, 5, 82, 13, (58, 44, 48))
        self.well(174, 20, 14, rows * 18, (120, 98, 74))
        for top, face, light, dark in ((0, BRASS, LIGHT_BRASS, DARK_BRASS), (15, (150, 130, 100), (178, 160, 128), (104, 86, 62))):
            self.draw.rectangle([200, top, 211, top + 14], fill=face, outline=dark)
            self.draw.line([201, top + 1, 210, top + 1], fill=light)
            for groove in (5, 7, 9):
                self.draw.line([203, top + groove, 208, top + groove], fill=dark)

    def save(self, name):
        self.image.save(f"{GUI}{name}.png")


def eddy_heart():
    screen = Screen("eddy", 195, 220)
    screen.slots(8, 21, 9, 5, STORED)
    screen.slots(8, 138, 9, 3, CARRIED)
    screen.slots(8, 196, 9, 1, CARRIED)
    screen.search(5)
    screen.draw.line([8, 134, 169, 134], fill=DARK_BRASS)
    screen.save("eddy_heart")


def essentia_engine():
    screen = Screen("engine", 195, 228)
    for x, fill in ((8, SHOWN), (71, STORED), (134, STORED)):
        screen.slots(x, 28, 3, 3, fill)
    screen.slots(8, 88, 6, 1, STORED)
    screen.slots(34, 106, 1, 1, SHOWN)
    screen.well(122, 90, 65, 10, (58, 44, 48))
    screen.slots(8, 146, 9, 3, CARRIED)
    screen.slots(8, 204, 9, 1, CARRIED)
    screen.draw.line([8, 142, 186, 142], fill=DARK_BRASS)
    screen.save("essentia_engine")


def zephyr():
    screen = Screen("zephyr", 195, 237)
    screen.slots(8, 21, 9, 4, STORED)
    screen.search(4)
    screen.slots(44, 97, 3, 3, CARRIED)
    screen.well(129, 110, 26, 26, CARRIED)
    draw = screen.draw
    draw.rectangle([104, 121, 114, 124], fill=DARK_BRASS)
    draw.polygon([(115, 116), (115, 129), (122, 122.5)], fill=DARK_BRASS)
    draw.line([8, 152, 186, 152], fill=DARK_BRASS)
    screen.slots(8, 155, 9, 3, CARRIED)
    screen.slots(8, 213, 9, 1, CARRIED)
    screen.save("zephyr")


def spout():
    screen = Screen("spout", 195, 214)
    screen.slots(8, 20, 1, 1, SHOWN)
    screen.draw.line([8, 127, 186, 127], fill=DARK_BRASS)
    screen.slots(8, 132, 9, 3, CARRIED)
    screen.slots(8, 190, 9, 1, CARRIED)
    screen.slots(1, 221, 9, 1, SHOWN)
    screen.save("spout")


def making():
    screen = Screen("making", 248, 220)
    screen.save("making")


eddy_heart()
essentia_engine()
zephyr()
spout()
making()
