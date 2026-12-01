"""Texture du Dévoreur des Profondeurs (mille-pattes cuirassé).

Source de textures/entity/devoreur.png et devoreur_eyes.png (128x64).
Lancer depuis la racine du projet :  python art/textures/entity/devoreur.py

Chaque boîte du modèle (DevourerModel.java) est listée ici avec sa taille (largeur x, hauteur y,
profondeur z) et sa position dans la texture (u, v). Le script peint chaque face selon la règle
de Minecraft :  dessus (u+d, v)  dessous (u+d+w, v)  côtés/avant/arrière sur la ligne v+d.
Les positions sont aussi celles écrites dans DevourerModel : si tu en changes une, change l'autre.
"""
import random
import sys
from pathlib import Path

from PIL import Image

W, H = 128, 64
ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "src/main/resources/assets/mcextended/textures/entity"

# nom : (u, v, w, h, d)
PLATE_W = [12, 14, 14, 14, 13, 12, 10, 8]
BOXES = {}


def box(name, u, v, w, h, d):
    BOXES[name] = (u, v, w, h, d)


# Plaques du dos (8 segments), 10 px de haut chacune.
box("plate0", 0, 0, 12, 4, 6)
box("plate1", 36, 0, 14, 4, 6)
box("plate2", 76, 0, 14, 4, 6)
box("plate3", 0, 10, 14, 4, 6)
box("plate4", 40, 10, 13, 4, 6)
box("plate5", 78, 10, 12, 4, 6)
box("plate6", 0, 20, 10, 4, 6)
box("plate7", 32, 20, 8, 4, 6)
# Tête et dessous de la tête.
box("head", 60, 20, 10, 5, 7)
box("jaw", 94, 20, 8, 2, 5)
# Ventres (un par largeur de segment).
box("belly0", 0, 32, 8, 2, 5)
box("belly1", 26, 32, 10, 2, 5)
box("belly4", 56, 32, 9, 2, 5)
box("belly6", 84, 32, 6, 2, 5)
box("belly7", 106, 32, 4, 2, 5)
# Crêtes du dos.
box("ridge0", 0, 39, 6, 1, 4)
box("ridge1", 20, 39, 8, 1, 4)
box("ridge4", 44, 39, 7, 1, 4)
box("ridge6", 66, 39, 4, 1, 4)
box("ridge7", 82, 39, 2, 1, 4)
# Pinces, antennes, pointes de la queue, pattes.
box("mandible", 0, 44, 2, 2, 5)
box("mandible_tip", 14, 44, 1, 2, 4)
box("antenna", 24, 44, 1, 1, 7)
box("tail", 40, 44, 1, 1, 6)
box("leg_upper", 54, 44, 6, 1, 1)
box("leg_lower", 68, 44, 1, 4, 1)

# Palette rubis (lumière en haut à gauche) : rouges profonds dans les creux, rubis vif sur les plaques.
# Mêmes teintes que la gemme du mod (art/textures/item/ruby.sprite.txt).
DS = ["#250006", "#3F000B", "#5E0008", "#7A0009", "#AA0001", "#C50010", "#ED1930"]
ORES = [
    ["#1B7F78", "#3FD6C6", "#A6F6EC"],  # diamant
    ["#8A6A12", "#E3C23A", "#FFF2A0"],  # or
    ["#0C6B32", "#22B95A", "#8EF0AE"],  # émeraude
    ["#8A4A00", "#FFB020", "#FFF1A8"],  # ambre (la couleur des yeux du Dévoreur)
]
BONE = ["#1A0508", "#2E0A10", "#4A1218", "#6E2028", "#9A3A40"]
EYE = ["#8A4A00", "#FFB020", "#FFF1A8"]

rng = random.Random(1337)


def hexc(c, a=255):
    c = c.lstrip("#")
    return (int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), a)


img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
eyes = Image.new("RGBA", (W, H), (0, 0, 0, 0))
px = img.load()
epx = eyes.load()


def put(x, y, c):
    px[x, y] = hexc(c) if isinstance(c, str) else c


def faces(name):
    """Rectangles (x, y, largeur, hauteur) de chaque face d'une boîte."""
    u, v, w, h, d = BOXES[name]
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "east": (u, v + d, d, h),
        "front": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h),
        "back": (u + d + w + d, v + d, w, h),
    }


def stone(rect, lo, hi, streaks=True):
    """Roche sombre : bruit + traînées horizontales comme l'ardoise des abîmes."""
    x0, y0, w, h = rect
    for y in range(h):
        row_bias = rng.choice([0, 0, 0, -1]) if streaks else 0
        for x in range(w):
            k = rng.randint(lo, hi) + row_bias
            if streaks and rng.random() < 0.18:
                k -= 1
            put(x0 + x, y0 + y, DS[max(0, min(len(DS) - 1, k))])


def plate_top(rect, ore_count):
    x0, y0, w, d = rect
    stone(rect, 3, 5)
    for x in range(w):
        put(x0 + x, y0, DS[6] if x < w - 1 else DS[5])  # arête avant éclairée
        put(x0 + x, y0 + d - 1, DS[1])  # recouvrement sombre à l'arrière
    for y in range(d):
        put(x0, y0 + y, DS[5] if y < d - 1 else DS[2])  # bord gauche éclairé
        put(x0 + w - 1, y0 + y, DS[2])  # bord droit dans l'ombre
    # Ligne de suture au milieu de la plaque.
    for y in range(1, d - 1):
        if rng.random() < 0.7:
            put(x0 + w // 2, y0 + y, DS[2])
    for _ in range(ore_count):
        ore(x0 + 1, y0 + 1, w - 2, d - 2)


def ore(x0, y0, w, h):
    """Un petit éclat de minerai (2 à 3 pixels) incrusté dans la roche."""
    if w < 2 or h < 2:
        return
    pal = rng.choice(ORES)
    x = x0 + rng.randrange(0, w - 1)
    y = y0 + rng.randrange(0, h - 1)
    put(x, y, pal[1])
    put(x + 1, y, pal[0])
    if rng.random() < 0.6:
        put(x, y + 1, pal[0])
    if rng.random() < 0.5:
        put(x, y, pal[2])


def side(rect, lo=2, hi=3):
    x0, y0, w, h = rect
    stone(rect, lo, hi)
    for x in range(w):
        put(x0 + x, y0, DS[hi + 1])  # haut de la tranche éclairé
        put(x0 + x, y0 + h - 1, DS[max(0, lo - 1)])


def fill(rect, colors):
    x0, y0, w, h = rect
    for y in range(h):
        for x in range(w):
            put(x0 + x, y0 + y, rng.choice(colors))


# --- Plaques -------------------------------------------------------------------
for i in range(8):
    f = faces(f"plate{i}")
    plate_top(f["top"], [1, 2, 1, 2, 1, 2, 1, 1][i])
    fill(f["bottom"], DS[0:2])
    for k in ("east", "west"):
        side(f[k])
    side(f["front"], 3, 4)
    side(f["back"], 1, 2)
    # Rivets : un petit éclat le long de chaque flanc.
    ore(*f["front"][:2], f["front"][2], 2) if i % 3 == 0 else None

# --- Crêtes ----------------------------------------------------------------------
for name in ("ridge0", "ridge1", "ridge4", "ridge6", "ridge7"):
    f = faces(name)
    x0, y0, w, d = f["top"]
    stone(f["top"], 4, 6)
    for x in range(w):
        put(x0 + x, y0, DS[6])
    for k in ("east", "west", "front", "back"):
        fill(f[k], DS[3:5])
    fill(f["bottom"], DS[1:2])

# --- Ventres ---------------------------------------------------------------------
for name in ("belly0", "belly1", "belly4", "belly6", "belly7"):
    f = faces(name)
    for k in f:
        fill(f[k], DS[0:3])
    # segments ventraux : petites bandes plus claires
    x0, y0, w, h = f["front"]
    for x in range(w):
        put(x0 + x, y0, DS[3])

# --- Tête ------------------------------------------------------------------------
f = faces("head")
plate_top(f["top"], 2)
fill(f["bottom"], DS[0:2])
for k in ("east", "west"):
    side(f[k], 2, 4)
side(f["back"], 1, 2)
# Face avant : front cuirassé, bouche sombre, yeux ambre.
x0, y0, w, h = f["front"]
stone(f["front"], 3, 4)
for x in range(w):
    put(x0 + x, y0, DS[6])
for x in range(2, w - 2):
    put(x0 + x, y0 + h - 1, "#0B0A0F")  # bouche
    put(x0 + x, y0 + h - 2, DS[1])
for ex in (1, w - 3):
    for dx, c in ((0, EYE[2]), (1, EYE[1])):
        put(x0 + ex + dx, y0 + 1, c)
        epx[x0 + ex + dx, y0 + 1] = hexc(c)
    put(x0 + ex, y0 + 2, EYE[0])
    put(x0 + ex + 1, y0 + 2, EYE[1])
    epx[x0 + ex, y0 + 2] = hexc(EYE[0])
    epx[x0 + ex + 1, y0 + 2] = hexc(EYE[1])
# Petits yeux secondaires sur le dessus, à l'avant.
tx, ty, tw, td = f["top"]
for ex in (2, tw - 3):
    put(tx + ex, ty + 1, EYE[1])
    epx[tx + ex, ty + 1] = hexc(EYE[1])

f = faces("jaw")
for k in f:
    fill(f[k], DS[0:3])
x0, y0, w, h = f["front"]
for x in range(w):
    put(x0 + x, y0 + h - 1, "#0B0A0F")

# --- Pinces (os sombre, pointe violacée) --------------------------------------------
for name, tip in (("mandible", False), ("mandible_tip", True)):
    f = faces(name)
    for k in f:
        fill(f[k], BONE[1:3])
    for k in ("top",):
        x0, y0, w, d = f[k]
        for y in range(d):
            put(x0, y0 + y, BONE[3])
    if tip:
        for k in ("top", "east", "west", "bottom"):
            x0, y0, w, h = f[k]
            # la pointe est vers l'avant (-z) : haut de la face du dessus, gauche/droite des côtés
            if k in ("top", "bottom"):
                for x in range(w):
                    put(x0 + x, y0, BONE[4])
                    put(x0 + x, y0 + 1, BONE[3])
        put(*f["front"][:2], BONE[4])
        x0, y0, w, h = f["east"]
        for y in range(h):
            put(x0 + w - 1, y0 + y, BONE[4])
        x0, y0, w, h = f["west"]
        for y in range(h):
            put(x0, y0 + y, BONE[4])

# --- Antennes, queue, pattes ---------------------------------------------------------
for name in ("antenna", "tail"):
    f = faces(name)
    for k in f:
        fill(f[k], [DS[2], DS[3]])
    x0, y0, w, d = f["top"]
    put(x0, y0, ORES[3][1])  # pointe ambre
    x0, y0, w, h = f["front"]
    put(x0, y0, ORES[3][1])

f = faces("leg_upper")
for k in f:
    fill(f[k], [DS[1], DS[2]])
x0, y0, w, d = f["top"]
for x in range(w):
    put(x0 + x, y0, DS[4] if x % 3 else DS[5])
f = faces("leg_lower")
for k in f:
    fill(f[k], [DS[1], DS[2]])
for k in ("east", "front", "west", "back"):
    x0, y0, w, h = f[k]
    put(x0, y0, DS[5])  # articulation
    put(x0, y0 + h - 1, BONE[3])  # griffe

img.save(OUT / "devoreur.png")
eyes.save(OUT / "devoreur_eyes.png")

# Contrôle : aucune boîte ne doit déborder ni en chevaucher une autre.
used = {}
for name, (u, v, w, h, d) in BOXES.items():
    for y in range(v, v + d + h):
        for x in range(u, u + 2 * (w + d)):
            if not (0 <= x < W and 0 <= y < H):
                sys.exit(f"{name} déborde de la texture")
            if (x, y) in used and used[(x, y)] != name:
                sys.exit(f"{name} chevauche {used[(x, y)]}")
            used[(x, y)] = name
print("OK :", OUT / "devoreur.png")
