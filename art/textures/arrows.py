"""Textures des pointes et des flèches en matériaux.

- Pointe de flèche (objet 16x16) : dessinée ici, une pointe en losange orientée vers le haut à droite, avec une
  arête claire au centre, la lumière en haut à gauche et une ligature sombre à l'arrière.
- Flèche (objet) et flèche en vol (entité) : la flèche de Minecraft dont seule la pointe (pixels gris) est
  repeinte avec la rampe du matériau ; le bois et les plumes ne changent pas.

Usage : python arrows.py <dossier des textures vanilla : item/arrow.png et entity/projectiles/arrow.png> <dossier textures du mod>
"""
import math, os, sys
from PIL import Image

RAMPS = {
    'copper':    ['3d1f12', '7a3b22', 'b5643f', 'e0875a', 'f6b38c'],
    'iron':      ['3a3a3d', '6b6c70', 'a3a4a8', 'd4d5d8', 'f5f5f5'],
    'gold':      ['5a3a07', 'a0700f', 'dca11d', 'f5cf3b', 'fff5a0'],
    'diamond':   ['0d3d3a', '1a8a80', '2fc9b8', '6eeedd', 'd8fff8'],
    'ruby':      ['3a0610', '8a1024', 'c81c38', 'ee4d62', 'ffb0bb'],
    'netherite': ['1d181b', '3a3237', '5a4f55', '7d7177', 'a69aa0'],
    'asterite':  ['171724', '35374f', '4b4f6e', '6d7298', 'a49ee6'],
}
BINDING = [(0x3b, 0x2a, 0x14), (0x6b, 0x4e, 0x26)]  # ligature en cuir


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def arrowhead(ramp):
    """Pointe en losange : pointe en (13,2), axe vers le bas à gauche."""
    ramp = [rgb(c) for c in ramp]
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    tip = (14.2, 1.8)
    d = (-1 / math.sqrt(2), 1 / math.sqrt(2))   # de la pointe vers l'arrière
    n = (1 / math.sqrt(2), 1 / math.sqrt(2))    # perpendiculaire (négatif = côté haut gauche, éclairé)
    kind = {}
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5 - tip[0], y + 0.5 - tip[1]
            u = px * d[0] + py * d[1]
            w = px * n[0] + py * n[1]
            if -0.3 <= u <= 9.0:
                # pointe fine qui s'élargit jusqu'aux ailerons, puis encoche nette vers la ligature
                half = u * 0.4 if u <= 7.5 else 0.6
                if abs(w) <= half + 0.3:
                    kind[(x, y)] = ('head', u, w)
                    continue
            if 9.0 < u <= 12.2 and abs(w) <= 0.75:
                kind[(x, y)] = ('bind', u, w)
    for (x, y), (k, u, w) in kind.items():
        edge = any((x + dx, y + dy) not in kind for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if k == 'bind':
            c = BINDING[0] if edge or (int(u * 1.4) % 2 == 0) else BINDING[1]
        elif edge:
            c = ramp[0]
        else:
            # arête centrale claire, côté haut gauche éclairé, côté bas droit dans l'ombre
            if u > 7.6:
                i = 1
            elif abs(w) < 0.5:
                i = 4 if u < 4 else 3
            elif w < 0:
                i = 3
            else:
                i = 2 if u < 4 else 1
            c = ramp[i]
        im.putpixel((x, y), c + (255,))
    return im


def repaint(src, ramp, is_head):
    """Repeint les pixels gris de la pointe avec la rampe, selon leur luminosité."""
    ramp = [rgb(c) for c in ramp]
    im = src.copy()
    pts = [(x, y) for y in range(im.height) for x in range(im.width) if im.getpixel((x, y))[3] and is_head(x, y, im.getpixel((x, y)))]
    ls = [lum(im.getpixel(p)) for p in pts]
    lo, hi = min(ls), max(ls)
    for p, l in zip(pts, ls):
        t = (l - lo) / max(1, hi - lo)
        im.putpixel(p, ramp[min(4, round(t * 4))] + (im.getpixel(p)[3],))
    return im


def grey(c):
    return max(c[:3]) - min(c[:3]) < 8


def main(vanilla, out):
    item = Image.open(os.path.join(vanilla, 'item/arrow.png')).convert('RGBA')
    entity = Image.open(os.path.join(vanilla, 'entity/projectiles/arrow.png')).convert('RGBA')
    os.makedirs(os.path.join(out, 'item'), exist_ok=True)
    os.makedirs(os.path.join(out, 'entity/projectiles'), exist_ok=True)
    for name, ramp in RAMPS.items():
        arrowhead(ramp).save(os.path.join(out, 'item', name + '_arrowhead.png'))
        repaint(item, ramp, lambda x, y, c: x >= 9 and y <= 6 and grey(c)).save(os.path.join(out, 'item', name + '_arrow.png'))
        repaint(entity, ramp, lambda x, y, c: 13 <= x <= 18 and 1 <= y <= 3 and grey(c)).save(
            os.path.join(out, 'entity/projectiles', name + '_arrow.png'))


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
