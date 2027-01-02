"""Original art for the Thaumation tab: the 32x32 icons of entries that are not about one block."""
import os, sys, numpy as np
from PIL import Image
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/thaumation/textures/research')
S, K = 32, 8
y, x = (np.mgrid[:S * K, :S * K] + .5) / K - 16
d, a = np.hypot(x, y), np.arctan2(y, x)

def save(name, layers):
    o = np.zeros((S * K, S * K, 4))
    for where, colour in layers:
        o[where] = [*colour, 255]
    p = np.array(Image.fromarray(o.astype('uint8')).resize((S, S), Image.BOX))
    p[..., 3] = np.where(p[..., 3] > 127, 255, 0)
    Image.fromarray(p).save(f'{OUT}/{name}.png', optimize=True)

def disc(angle, far, r):
    return np.hypot(x - far * np.cos(angle), y - far * np.sin(angle)) < r

# The storm closing around the seed: many tight turns, and nothing at all in the middle.
arm = np.cos(3 * a + np.log(d + 1) * 8)
save('gyre', [
    (d < 15, (18, 12, 34)), ((d < 14.4) & (arm > -.2), (24, 62, 92)), ((d < 13.8) & (arm > .35), (46, 140, 164)),
    ((d < 13) & (arm > .82), (178, 240, 240)), (d < 7.4, (46, 18, 82)), (d < 6.6, (150, 84, 222)),
    ((d < 6.6) & (x + y < -4), (226, 190, 255)), (d < 5.2, (4, 2, 10))])

# The sleeping storm, and the three essentia it asks for, each with its ribbon.
layers = []
for angle, dark, light in ((-np.pi / 2, (150, 140, 70), (255, 246, 176)), (np.pi / 6, (72, 42, 128), (186, 132, 255)), (5 * np.pi / 6, (26, 92, 120), (120, 226, 255))):
    bend = np.angle(np.exp(1j * (a - angle - (11 - d) * .09)))
    layers += [((d < 11) & (np.abs(bend) * d < 1.5), dark), ((d < 11) & (np.abs(bend) * d < .7), light),
               (disc(angle, 11.4, 4.3), (96, 62, 20)), (disc(angle, 11.4, 3.6), (222, 172, 82)), (disc(angle, 11.4, 2.6), dark), (disc(angle, 11.4, 1.7), light)]
arm = np.cos(2 * a + np.log(d + 1) * 4.6)
save('the_calling', layers + [(d < 6, (8, 22, 32)), ((d < 5.6) & (arm > 0), (20, 92, 112)), ((d < 5.2) & (arm > .6), (88, 204, 210)), (d < 1.5, (255, 255, 246))])
