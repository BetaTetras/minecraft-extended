"""Textures du Chevalier déchu (dessin original).

- entity/chevalier_dechu.png (64x64, patron d'un skin de joueur avec la 2e couche) : armure de chevalier en
  plaques et cotte de mailles, grand heaume à fente lumineuse, tabard bleu nuit élimé, cape déchirée dans le dos.
  Le jeu la dessine translucide et bleutée : la texture reste claire et contrastée pour se lire à travers.
- entity/chevalier_dechu_fissure.png : la même, avec l'aura fissurée (phase 3) : fêlures cyan lumineuses.
- item/spectral_blade.png (16x16) : la lame spectrale (épée fantôme du chevalier et de L'âme spectrale).

Lumière en haut à gauche. Usage : python knight.py <dossier textures du mod>
"""
import os, random, sys
from PIL import Image

P = {
    'K': '1b2433',  # contour / creux
    'D': '3b4a60',  # ombre des plaques
    'M': '6a809c',  # plaque, demi-teinte
    'L': 'a3b9d2',  # plaque claire
    'H': 'd9e7f5',  # arête éclairée
    'W': 'ffffff',  # éclat (fente du heaume)
    'C': '8ff0ff',  # lueur spectrale
    'c': '4fb8d8',  # lueur sombre
    'T': '24345e',  # tabard bleu nuit
    't': '35508a',  # tabard, pli éclairé
    'S': 'c6ccd6',  # rivets, bordure argent terni
}


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


class Skin:
    def __init__(self):
        self.im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))

    def px(self, x, y, k):
        self.im.putpixel((x, y), rgb(P[k]))

    def rect(self, x, y, w, h, k):
        for j in range(h):
            for i in range(w):
                self.px(x + i, y + j, k)

    def face(self, x, y, rows):
        for j, row in enumerate(rows):
            for i, k in enumerate(row):
                if k != '.':
                    self.px(x + i, y + j, k)

    def box(self, u, v, w, h, d, faces):
        """faces : dict top/bottom/right/front/left/back -> fonction(x, y, largeur, hauteur)."""
        spots = {
            'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d),
            'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
            'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h),
        }
        for name, (x, y, fw, fh) in spots.items():
            if name in faces:
                faces[name](x, y, fw, fh)


def plate(s, x, y, w, h, light=True):
    """Plaque d'armure : claire en haut à gauche, sombre en bas à droite, arête nette."""
    for j in range(h):
        for i in range(w):
            k = 'M'
            if j == 0 or (i == 0 and light):
                k = 'L'
            if j == h - 1 or i == w - 1:
                k = 'D'
            s.px(x + i, y + j, k)


def mail(s, x, y, w, h):
    """Cotte de mailles : anneaux en quinconce."""
    for j in range(h):
        for i in range(w):
            s.px(x + i, y + j, 'M' if (i + j) % 2 == 0 else 'D')
        if j % 2 == 0:
            s.px(x, y + j, 'L')


# --- Heaume ---------------------------------------------------------------

HELM_FRONT = [
    'LHHHHHHL',
    'LLLHLLLD',
    'MLLHLLMD',
    'KCWKKWCK',
    'MLLHLLMD',
    'MLDHDLMD',
    'MMDHDDMD',
    'DDDDDDDK',
]
HELM_SIDE = [
    'LLLLLLLD',
    'LMMMMMMD',
    'LMSMMSMD',
    'KKKKKKKK',
    'LMMMMMMD',
    'LMMSMMMD',
    'MMMMMMMD',
    'DDDDDDDK',
]
HELM_BACK = [
    'LLLLLLLD',
    'LMMMMMMD',
    'LMMMMMMD',
    'LMMDMMMD',
    'LMMDMMMD',
    'LMMDMMMD',
    'MMMMMMMD',
    'DDDDDDDK',
]
HELM_TOP = [
    'LLLHHLLL',
    'LMMHHMMD',
    'LMMHHMMD',
    'LMMHHMMD',
    'LMMHHMMD',
    'LMMHHMMD',
    'LMMHHMMD',
    'DDDHHDDD',
]


def head(s):
    s.box(0, 0, 8, 8, 8, {
        'top': lambda x, y, w, h: s.face(x, y, HELM_TOP),
        'bottom': lambda x, y, w, h: s.rect(x, y, w, h, 'K'),
        'front': lambda x, y, w, h: s.face(x, y, HELM_FRONT),
        'right': lambda x, y, w, h: s.face(x, y, HELM_SIDE),
        'left': lambda x, y, w, h: s.face(x, y, [r[::-1] for r in HELM_SIDE]),
        'back': lambda x, y, w, h: s.face(x, y, HELM_BACK),
    })
    # 2e couche : une crête lumineuse sur le dessus du heaume.
    s.box(32, 0, 8, 8, 8, {
        'top': lambda x, y, w, h: s.face(x, y, ['...cc...', '...CC...', '...CC...', '...CC...', '...CC...', '...cc...', '........', '........']),
        'front': lambda x, y, w, h: s.face(x, y, ['...cc...'] + ['........'] * 7),
        'back': lambda x, y, w, h: s.face(x, y, ['...cc...', '...cc...'] + ['........'] * 6),
    })


# --- Torse ----------------------------------------------------------------

CHEST_FRONT = [
    'LHHHHHHL',
    'LLLHHLLD',
    'LMMHHMMD',
    'DLMHHMDD',
    'KTtTTtTK',
    'STtCCtTS',
    'KTtCCtTK',
    'SSSSSSSS',
    'KTtTTtTK',
    'KTtTTtTK',
    'KTtTTtTK',
    'KTt.TtTK',
]
CHEST_BACK = [
    'LLLLLLLD',
    'LMMMMMMD',
    'LMMDDMMD',
    'LMMDDMMD',
    'LMMMMMMD',
    'MMMMMMMD',
    'DDDDDDDD',
    'SSSSSSSS',
    'LMMMMMMD',
    'LMMMMMMD',
    'MMMMMMMD',
    'DDDDDDDK',
]


def body(s):
    s.box(16, 16, 8, 12, 4, {
        'top': lambda x, y, w, h: plate(s, x, y, w, h),
        'bottom': lambda x, y, w, h: s.rect(x, y, w, h, 'D'),
        'front': lambda x, y, w, h: s.face(x, y, CHEST_FRONT),
        'back': lambda x, y, w, h: s.face(x, y, CHEST_BACK),
        'right': lambda x, y, w, h: (plate(s, x, y, w, 4), mail(s, x, y + 4, w, 3), s.rect(x, y + 7, w, 1, 'S'), mail(s, x, y + 8, w, 4)),
        'left': lambda x, y, w, h: (plate(s, x, y, w, 4), mail(s, x, y + 4, w, 3), s.rect(x, y + 7, w, 1, 'S'), mail(s, x, y + 8, w, 4)),
    })
    # 2e couche : la cape déchirée dans le dos (le reste est transparent).
    rng = random.Random(7)

    def cape(x, y, w, h):
        for j in range(h):
            for i in range(w):
                torn = j >= h - 3 and rng.random() < (0.25 + 0.25 * (j - (h - 3)))
                if j >= 1 and not torn:
                    s.px(x + i, y + j, 't' if i in (1, 5) else 'T')
            if j == 1:
                s.rect(x, y + j, w, 1, 'S')
    s.box(16, 32, 8, 12, 4, {'back': cape})


# --- Bras et jambes -------------------------------------------------------

def arm(s, u, v, mirror=False):
    def side(x, y, w, h):
        plate(s, x, y, w, 3)          # spalière
        s.px(x + 1, y + 1, 'S')
        mail(s, x, y + 3, w, 5)       # mailles
        plate(s, x, y + 8, w, 4)      # gantelet
        s.px(x, y + 8, 'H')

    s.box(u, v, 4, 12, 4, {
        'top': lambda x, y, w, h: (plate(s, x, y, w, h), s.px(x, y, 'H')),
        'bottom': lambda x, y, w, h: s.rect(x, y, w, h, 'D'),
        'front': side, 'back': side, 'right': side, 'left': side,
    })


def leg(s, u, v):
    def side(x, y, w, h):
        mail(s, x, y, w, 4)           # cuissard de mailles
        plate(s, x, y + 4, w, 2)      # genouillère
        s.px(x + 1, y + 4, 'H')
        plate(s, x, y + 6, w, 4)      # jambière
        s.rect(x, y + 10, w, 2, 'D')  # soleret
        s.rect(x, y + 11, w, 1, 'K')

    s.box(u, v, 4, 12, 4, {
        'top': lambda x, y, w, h: s.rect(x, y, w, h, 'D'),
        'bottom': lambda x, y, w, h: s.rect(x, y, w, h, 'K'),
        'front': side, 'back': side, 'right': side, 'left': side,
    })


def skin(cracked):
    s = Skin()
    head(s)
    body(s)
    arm(s, 40, 16)
    arm(s, 32, 48, mirror=True)
    leg(s, 0, 16)
    leg(s, 16, 48)
    if cracked:
        crack(s)
    return s.im


def crack(s):
    """Phase 3 : l'aura se fissure. Fêlures lumineuses qui partent des bords et se ramifient."""
    rng = random.Random(31)
    # Zones peintes de la 1re couche (on ne fissure que l'armure, pas le vide du patron).
    zones = [(0, 8, 32, 8), (16, 20, 24, 12), (40, 20, 16, 12), (32, 52, 16, 12), (0, 20, 16, 12), (16, 52, 16, 12)]
    for (zx, zy, zw, zh) in zones:
        for _ in range(max(3, zw * zh // 40)):
            x = zx + rng.randrange(zw)
            y = zy + rng.randrange(zh)
            for step in range(rng.randint(4, 8)):
                if not (zx <= x < zx + zw and zy <= y < zy + zh):
                    break
                if s.im.getpixel((x, y))[3] == 0:
                    break
                s.px(x, y, 'C' if step % 3 else 'W')
                x += rng.choice((-1, 1))
                y += rng.choice((0, 1, 1))


# --- Lame spectrale (objet 16x16) -----------------------------------------

BLADE = [
    'palette',
    '.  transparent',
    'o  #12304a   contour',
    'd  #2f78a8   ombre de la lame',
    'm  #5fb6e0   lame',
    'l  #a8ecff   arête claire',
    'w  #ffffff   éclat',
    'g  #3d4d7a   garde (argent spectral sombre)',
    'G  #8fa2d0   garde claire',
    'h  #1f2a4a   poignée',
    'H  #44567f   poignée claire',
    'p  #8ff0ff   pommeau lumineux',
    'grid',
    '.............ooo',
    '............olwo',
    '...........olmdo',
    '..........olmdo.',
    '.........olmdo..',
    '........olmdo...',
    '.......olmdo....',
    '......olmdo.....',
    '..oo.olmdo......',
    '..oGoolmdo......',
    '...ogGmdo.......',
    '....ogGo........',
    '...ohHgGo.......',
    '..ohHo.oGo......',
    '.opho...oo......',
    '.ooo............',
]


def grid_image(lines):
    pal, grid, mode = {}, [], ''
    for raw in lines:
        if raw in ('palette', 'grid'):
            mode = raw
            continue
        if mode == 'palette':
            k, v = raw.split()[0], raw.split()[1]
            pal[k] = None if v == 'transparent' else rgb(v.lstrip('#'))
        else:
            grid.append(raw)
    im = Image.new('RGBA', (len(grid[0]), len(grid)), (0, 0, 0, 0))
    for y, row in enumerate(grid):
        for x, k in enumerate(row):
            if pal.get(k):
                im.putpixel((x, y), pal[k])
    return im


if __name__ == '__main__':
    out = sys.argv[1]
    skin(False).save(os.path.join(out, 'entity', 'chevalier_dechu.png'))
    skin(True).save(os.path.join(out, 'entity', 'chevalier_dechu_fissure.png'))
    grid_image(BLADE).save(os.path.join(out, 'item', 'spectral_blade.png'))
    print('ok')
