"""Minerai d'astérite : la roche météorique du mod avec des morceaux de métal d'astérite incrustés.

Côté : quatre éclats de métal comme les minerais vanilla. Dessus : un gros éclat poli, scié à plat, qui
montre le quadrillage du fer météorique, plus deux petits éclats.
Codes : '.' = roche, 'o' = bord sombre du métal, '1' à '4' = du plus sombre au plus clair, '*' = reflet.

Usage : python asterite_ore.py <meteor_rock.png> <dossier de sortie>
"""
import os, sys
from PIL import Image

RAMP = {'o': '191a2a', '1': '3a3d5c', '2': '5b6090', '3': '8990c6', '4': 'b6b2ee', '*': 'dcd8ff'}

SIDE = [
    "................",
    "..oo.......oo...",
    ".o4*o.....o44o..",
    ".o321o....o332o.",
    "..o21o.....oo...",
    "...oo...........",
    ".......ooo......",
    "......o4*3o.....",
    "......o4321o....",
    ".......o21o..oo.",
    "........oo..o43o",
    ".oo.........o21o",
    "o44o.........oo.",
    "o321o...........",
    ".o21o...........",
    "..oo............",
]

TOP = [
    "................",
    ".oo.............",
    "o4*o............",
    "o21o.....oo.....",
    ".oo....oo44oo...",
    "......o4*3434o..",
    ".....o43432343o.",
    ".....o34323432o.",
    ".....o43232321o.",
    "......o3232321o.",
    ".......o212121o.",
    "........oo1oo...",
    "..........o.....",
    "............oo..",
    "...........o43o.",
    "............oo..",
]


def draw(rock, grid, out):
    im = rock.copy().convert('RGBA')
    assert len(grid) == 16 and all(len(r) == 16 for r in grid)
    for y, row in enumerate(grid):
        for x, c in enumerate(row):
            if c != '.':
                h = RAMP[c]
                im.putpixel((x, y), tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,))
    im.save(out)


if __name__ == '__main__':
    rock = Image.open(sys.argv[1])
    draw(rock, SIDE, os.path.join(sys.argv[2], 'asterite_ore.png'))
    # le dessus part de la roche tournée, pour ne pas répéter le côté
    draw(rock.transpose(Image.Transpose.ROTATE_90), TOP, os.path.join(sys.argv[2], 'asterite_ore_top.png'))
