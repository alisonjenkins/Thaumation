"""The original background of the Eddy Heart's screen: parchment in an arcane wood and brass frame.
usage, from the repository root with Pillow installed: python3 dev/art/screen.py"""
import math, random
from PIL import Image, ImageDraw

W, H = 195, 220
BAR = (174, 20, 14, 90)
OUT = "src/main/resources/assets/thaumation/textures/gui/eddy_heart.png"
WOOD, BRASS, DARK_BRASS, LIGHT_BRASS = (74, 50, 68), (186, 138, 62), (112, 76, 34), (238, 204, 128)
random.seed("eddy")
image = Image.new("RGBA", (256, 256))
draw = ImageDraw.Draw(image)


def smooth(x, y):
    return math.sin(x / 17 + math.sin(y / 23) * 2) + math.sin(y / 13 + math.cos(x / 29) * 2)


for y in range(H):
    for x in range(W):
        edge = min(x, y, W - 1 - x, H - 1 - y)
        if edge < 4:
            k = 1 + 0.10 * math.sin((x if y < 4 or y > H - 5 else y) / 3) + random.uniform(-0.06, 0.06)
            colour = tuple(c * k for c in WOOD)
        else:
            k = 0.97 + 0.02 * smooth(x, y) + random.uniform(-0.012, 0.012) - 0.16 * math.exp(-(edge - 4) / 5)
            colour = tuple(c * k for c in (222, 201, 160))
        image.putpixel((x, y), (*(max(0, min(255, round(c))) for c in colour), 255))
draw.rectangle([0, 0, W - 1, H - 1], outline=(38, 24, 36))
draw.rectangle([4, 4, W - 5, H - 5], outline=DARK_BRASS)
draw.rectangle([3, 3, W - 4, H - 4], outline=BRASS)
for cx in (0, W - 9):
    for cy in (0, H - 9):
        draw.rectangle([cx, cy, cx + 8, cy + 8], fill=BRASS, outline=DARK_BRASS)
        draw.line([cx + 1, cy + 1, cx + 7, cy + 1], fill=LIGHT_BRASS)
        draw.rectangle([cx + 3, cy + 3, cx + 5, cy + 5], fill=(70, 196, 204), outline=(36, 110, 122))


def well(x, y, w, h, fill):
    draw.rectangle([x, y, x + w - 1, y + h - 1], fill=fill)
    draw.line([x, y + h - 1, x, y, x + w - 1, y], fill=(92, 68, 46))
    draw.line([x + 1, y + h - 1, x + w - 1, y + h - 1, x + w - 1, y + 1], fill=(244, 230, 196))


def slots(x, y, columns, rows, fill):
    for row in range(rows):
        for column in range(columns):
            well(x + column * 18 - 1, y + row * 18 - 1, 18, 18, fill)


slots(8, 21, 9, 5, (74, 92, 104))
slots(8, 138, 9, 3, (168, 144, 108))
slots(8, 196, 9, 1, (168, 144, 108))
well(89, 5, 82, 13, (58, 44, 48))
well(*BAR, (120, 98, 74))
draw.line([8, 134, 169, 134], fill=DARK_BRASS)
for top, face, light, dark in ((0, BRASS, LIGHT_BRASS, DARK_BRASS), (15, (150, 130, 100), (178, 160, 128), (104, 86, 62))):
    draw.rectangle([200, top, 211, top + 14], fill=face, outline=dark)
    draw.line([201, top + 1, 210, top + 1], fill=light)
    for groove in (5, 7, 9):
        draw.line([203, top + groove, 208, top + groove], fill=dark)
image.save(OUT)
