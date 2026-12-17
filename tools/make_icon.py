"""Erzeugt das Mod-Icon: ein Grasblock als Pixel-Art, davor drei Schieberegler.

Gezeichnet wird auf 32x32 Pixeln und dann ohne Weichzeichnen vergrößert.
Aufruf: python tools/make_icon.py [Ziel] [Größe]
"""
import random
import sys

from PIL import Image, ImageDraw

out = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/supersettings/icon.png"
size = int(sys.argv[2]) if len(sys.argv) > 2 else 128
N = 32
rnd = random.Random(5)
img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
d = ImageDraw.Draw(img)

# Grasblock: oben Gras mit unregelmäßigem Rand, darunter Erde
GRASS = [(106, 170, 64), (94, 156, 54), (121, 186, 76), (84, 140, 48)]
DIRT = [(134, 96, 67), (121, 85, 58), (148, 108, 76), (108, 75, 50)]
for x in range(1, N - 1):
    depth = 8 + rnd.choice([0, 1, 1, 2, 3])
    for y in range(1, N - 1):
        c = rnd.choice(GRASS if y < depth else DIRT)
        if y == depth:
            c = (74, 60, 36)  # Schatten unter dem Gras
        img.putpixel((x, y), c + (255,))

# Dunkler Rand mit abgeschnittenen Ecken
d.rectangle([0, 0, N - 1, N - 1], outline=(38, 30, 24, 255))
for p in [(0, 0), (N - 1, 0), (0, N - 1), (N - 1, N - 1)]:
    img.putpixel(p, (0, 0, 0, 0))

# Regler: dunkle Schiene, farbig bis zum Griff
for y, knob, color in [(7, 21, (255, 216, 102)), (15, 9, (112, 214, 255)), (23, 16, (255, 110, 100))]:
    d.rectangle([4, y, 27, y + 3], fill=(24, 22, 28, 255))
    d.rectangle([5, y + 1, 26, y + 2], fill=(70, 66, 78, 255))
    d.rectangle([5, y + 1, knob, y + 2], fill=color + (255,))
    d.rectangle([knob - 1, y - 2, knob + 3, y + 5], fill=(24, 22, 28, 255))
    d.rectangle([knob, y - 1, knob + 2, y + 4], fill=(222, 222, 228, 255))
    d.line([knob, y - 1, knob + 2, y - 1], fill=(255, 255, 255, 255))
    d.line([knob, y + 4, knob + 2, y + 4], fill=(150, 150, 160, 255))

img.resize((size, size), Image.NEAREST).save(out)
print("icon ->", out)
