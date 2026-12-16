"""Erzeugt das Mod-Icon (128x128, Platzhalter): drei Schieberegler."""
import sys
from PIL import Image, ImageDraw

out = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/supersettings/icon.png"
S = 128
img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
d.rounded_rectangle([4, 4, S - 5, S - 5], radius=18, fill=(34, 40, 56, 255), outline=(255, 216, 102, 255), width=4)
for y, x, color in ((36, 84, (120, 220, 120)), (64, 46, (255, 216, 102)), (92, 70, (235, 95, 95))):
    d.rounded_rectangle([22, y - 4, 106, y + 4], radius=4, fill=(70, 78, 100, 255))
    d.rounded_rectangle([22, y - 4, x, y + 4], radius=4, fill=color + (255,))
    d.rounded_rectangle([x - 8, y - 11, x + 8, y + 11], radius=4, fill=(235, 238, 245, 255), outline=(20, 22, 30, 255), width=2)
img.save(out)
print("icon ->", out)
