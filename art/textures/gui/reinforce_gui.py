"""Génère la fenêtre de l'enclume en netherite (textures/gui/reinforce.png) et les petites
icônes de grade affichées sur les objets (textures/gui/grade_icons.png).
Maquette validée par l'auteur : fond gris clair Minecraft, bandeau netherite et bande dorée en haut,
cases « Objet » et « Matériau » empilées à gauche, flèche, grande case résultat (objet grisé + « ? »).
Lancer depuis la racine du projet : python art/textures/gui/reinforce_gui.py"""
import colorsys
from PIL import Image

OUT = 'src/main/resources/assets/mcextended/textures/gui/'
W, H = 176, 166

OUTLINE = (0, 0, 0)
WHITE = (255, 255, 255)
BASE = (198, 198, 198)     # gris clair des fenêtres du jeu
SHADE = (85, 85, 85)
SLOT_BG = (139, 139, 139)
SLOT_DARK = (55, 55, 55)
NETHERITE = (46, 38, 40)   # bandeau #2E2628
NETHERITE_HI = (74, 64, 67)
GOLD = (200, 138, 30)      # #C88A1E
GOLD_LO = (122, 78, 18)    # #7A4E12

# Positions (coin haut-gauche du cadre des cases), en accord avec ReinforceMenu.
ITEM_SLOT = (61, 19)
MATERIAL_SLOT = (61, 41)
RESULT_FRAME = (114, 25, 26)   # x, y, taille

img = Image.new('RGBA', (256, 256), (0, 0, 0, 0))


def rect(x0, y0, x1, y1, c):
    for y in range(y0, y1):
        for x in range(x0, x1):
            img.putpixel((x, y), c + (255,))


# --- Panneau du jeu : contour noir aux coins arrondis, biseau blanc / gris foncé ---
rect(2, 0, W - 3, 1, OUTLINE); rect(3, H - 1, W - 2, H, OUTLINE)
rect(0, 2, 1, H - 3, OUTLINE); rect(W - 1, 3, W, H - 2, OUTLINE)
for p in [(1, 1), (W - 3, 1), (W - 2, 2), (1, H - 3), (2, H - 2), (W - 2, H - 2)]:
    img.putpixel(p, OUTLINE + (255,))
rect(1, 2, W - 1, H - 1, BASE); rect(2, 1, W - 3, 2, WHITE)
rect(1, 2, W - 3, 3, WHITE); rect(1, 2, 3, H - 3, WHITE); rect(2, 1, 3, H - 2, WHITE)
rect(3, H - 3, W - 1, H - 1, SHADE); rect(W - 3, 3, W - 1, H - 1, SHADE)
rect(2, H - 3, 3, H - 2, BASE); rect(W - 3, 2, W - 2, 3, BASE)
rect(3, 3, W - 3, H - 3, BASE)

# --- Bandeau netherite en haut, bande dorée dessous ---
rect(3, 3, W - 3, 15, NETHERITE)
rect(3, 3, W - 3, 4, NETHERITE_HI)
rect(3, 15, W - 3, 16, GOLD)
rect(3, 16, W - 3, 17, GOLD_LO)


def slot(x, y, size=18):
    """Case creusée du jeu : gris foncé en haut à gauche, blanc en bas à droite."""
    rect(x, y, x + size, y + size, SLOT_BG)
    rect(x, y, x + size - 1, y + 1, SLOT_DARK); rect(x, y, x + 1, y + size - 1, SLOT_DARK)
    rect(x + 1, y + size - 1, x + size, y + size, WHITE); rect(x + size - 1, y + 1, x + size, y + size, WHITE)
    img.putpixel((x + size - 1, y), SLOT_BG + (255,)); img.putpixel((x, y + size - 1), SLOT_BG + (255,))


for row in range(3):
    for col in range(9):
        slot(7 + col * 18, 83 + row * 18)
for col in range(9):
    slot(7 + col * 18, 141)
slot(*ITEM_SLOT)
slot(*MATERIAL_SLOT)

# Grande case résultat avec un liseré doré.
rx, ry, rs = RESULT_FRAME
rect(rx - 1, ry - 1, rx + rs + 1, ry + rs + 1, GOLD_LO)
rect(rx - 1, ry - 1, rx + rs, ry, GOLD); rect(rx - 1, ry - 1, rx, ry + rs, GOLD)
slot(rx, ry, rs)

# Flèche grise (comme celles du jeu) entre les cases et le résultat, centrée sur y = 38.
ARROW_DARK = (139, 139, 139)
ARROW_LIGHT = (255, 255, 255)
for d in range(7):
    rect(102 + d, 32 + d, 103 + d, 45 - d, ARROW_DARK)
rect(86, 36, 102, 41, ARROW_DARK)
rect(86, 36, 102, 37, ARROW_LIGHT)

img.save(OUT + 'reinforce.png')

# --- Petites icônes de grade (7×7) : Commun, Rare, Épique, Légendaire, Originelle, puis 8 images de l'Unique ---
icons = Image.new('RGBA', (128, 8), (0, 0, 0, 0))
DARK = (85, 85, 85)


def mini_piece(dx, dy):
    if abs(dx) + abs(dy) > 3 or abs(dx) == abs(dy):
        return None
    if dy < 0 and abs(dx) < abs(dy): return 0
    if dx > 0 and abs(dy) < abs(dx): return 1
    if dy > 0 and abs(dx) < abs(dy): return 2
    return 3


specs = [((170, 170, 170), 1), ((85, 85, 255), 2), ((170, 0, 170), 3), ((255, 170, 0), 4)]
for g, (col, n) in enumerate(specs):
    for y in range(7):
        for x in range(7):
            p = mini_piece(x - 3, y - 3)
            if p is not None:
                icons.putpixel((g * 8 + x, y), (col if p < n else DARK) + (255,))
for y in range(7):
    for x in range(7):
        dx, dy = x - 3, y - 3
        p = mini_piece(dx, dy)
        if p is None or (p in (0, 2) and dx == 0 and abs(dy) == 2) or (p in (1, 3) and dy == 0 and abs(dx) == 2):
            continue
        icons.putpixel((4 * 8 + x, y), (220, 30, 40, 255))
for f in range(8):
    for y in range(7):
        for x in range(7):
            if abs(x - 3) + abs(y - 3) > 3:
                continue
            r, g, b = colorsys.hsv_to_rgb(((x + y) / 12.0 + f / 8.0) % 1.0, 0.75, 1.0)
            icons.putpixel(((5 + f) * 8 + x, y), (int(r * 255), int(g * 255), int(b * 255), 255))
icons.save(OUT + 'grade_icons.png')
print('ok')
