"""Texture d'un tentacule du Calamar géant de l'End (128x64).

Source de textures/entity/tentacule_calamar.png.
Lancer depuis la racine du projet :  python art/textures/entity/tentacule_calamar.py

Boîtes du modèle (KrakenTentacleModel.java), même règle de Minecraft que devoreur.py :
dessus (u+d, v), dessous (u+d+w, v), puis sur la ligne v+d : côté (u), avant (u+d), autre côté (u+d+w),
arrière (u+2d+w). L'avant (-Z) est l'intérieur du tentacule, tourné vers l'île : le ventre clair.
"""
from pathlib import Path

from PIL import Image

W, H = 128, 64
ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "src/main/resources/assets/mcextended/textures/entity"

# Palette : peau violet-noir de l'End, ventre lavande, ventouses pâles.
BACK_DARK = (22, 10, 32)
BACK = (44, 22, 62)
SIDE = (66, 34, 92)
SIDE_LIGHT = (96, 54, 128)
BELLY = (150, 104, 176)
BELLY_LIGHT = (186, 146, 206)
RING = (30, 14, 42)
SUCKER = (214, 184, 228)
SUCKER_EDGE = (160, 120, 184)
SUCKER_HOLE = (58, 24, 74)
GLOW = (176, 92, 230)

img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
px = img.load()


def lerp(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def put(x, y, c):
    px[x, y] = (*c, 255)


def face(x0, y0, w, h, color_at):
    for y in range(h):
        for x in range(w):
            put(x0 + x, y0 + y, color_at(x, y, w, h))


def ring_shade(c, y, h):
    """Un anneau sombre en haut et en bas de chaque segment (les jointures)."""
    if y == 0 or y == h - 1:
        return lerp(c, RING, 0.55)
    if y == 1 or y == h - 2:
        return lerp(c, RING, 0.2)
    return c


def belly(x, y, w, h):
    # Ventre : clair au milieu, plus sombre vers les bords, une ligne centrale légèrement plus claire.
    edge = abs((x + 0.5) / w - 0.5) * 2.0
    c = lerp(BELLY_LIGHT, BELLY, edge * 1.1)
    c = lerp(c, SIDE, max(0.0, edge - 0.75) * 2.5)
    return ring_shade(c, y, h)


def side(front_left):
    def color(x, y, w, h):
        # Du ventre (côté avant) au dos (côté arrière).
        t = (x + 0.5) / w
        t = 1.0 - t if front_left else t
        if t < 0.15:
            c = lerp(BELLY, SIDE_LIGHT, t / 0.15)
        else:
            c = lerp(SIDE_LIGHT, BACK, (t - 0.15) / 0.85)
        # Une fine ligne lumineuse le long du flanc, comme une veine d'énergie de l'End.
        if abs(t - 0.45) < 0.5 / w:
            c = lerp(c, GLOW, 0.5)
        return ring_shade(c, y, h)
    return color


def back(x, y, w, h):
    # Dos : sombre, avec deux taches plus claires en losange par segment.
    edge = abs((x + 0.5) / w - 0.5) * 2.0
    c = lerp(BACK, BACK_DARK, edge * 0.8)
    cx, cy = w / 2 - 0.5, h / 2 - 0.5
    d = abs(x - cx) / (w * 0.22) + abs(y - cy) / (h * 0.3)
    if d < 1.0:
        c = lerp(c, SIDE, (1.0 - d) * 0.8)
    return ring_shade(c, y, h)


def cap(x, y, w, h):
    edge = max(abs((x + 0.5) / w - 0.5), abs((y + 0.5) / h - 0.5)) * 2.0
    return lerp(SIDE, BACK_DARK, edge)


def box(u, v, w, h, d, front, sides=True):
    face(u + d, v, w, d, cap)
    face(u + d + w, v, w, d, cap)
    # Les deux côtés : le ventre est du côté de la face avant.
    face(u, v + d, d, h, side(front_left=False))
    face(u + d, v + d, w, h, front)
    face(u + d + w, v + d, d, h, side(front_left=True))
    face(u + 2 * d + w, v + d, w, h, back)


# Segment (20 x 16 x 20) et pointe (12 x 14 x 12).
box(0, 0, 20, 16, 20, belly)
box(80, 0, 12, 14, 12, belly)


# Ventouse (8 x 8 x 2) : un disque pâle avec un creux sombre au milieu.
def sucker_front(x, y, w, h):
    r = ((x + 0.5 - w / 2) ** 2 + (y + 0.5 - h / 2) ** 2) ** 0.5
    if r > 4.0:
        return SUCKER_EDGE
    if r > 3.0:
        return lerp(SUCKER_EDGE, SUCKER, 0.5)
    if r > 1.6:
        return lerp(SUCKER, BELLY_LIGHT, (3.0 - r) / 1.4 * 0.4)
    return lerp(SUCKER_HOLE, SUCKER_EDGE, r / 1.6 * 0.5)


def sucker_rim(x, y, w, h):
    return lerp(SUCKER_EDGE, BELLY, 0.3)


u, v, w, h, d = 0, 40, 8, 8, 2
face(u + d, v, w, d, sucker_rim)
face(u + d + w, v, w, d, sucker_rim)
face(u, v + d, d, h, sucker_rim)
face(u + d, v + d, w, h, sucker_front)
face(u + d + w, v + d, d, h, sucker_rim)
face(u + 2 * d + w, v + d, w, h, sucker_rim)

OUT.mkdir(parents=True, exist_ok=True)
img.save(OUT / "tentacule_calamar.png")
print("ok", OUT / "tentacule_calamar.png")
