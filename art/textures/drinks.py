"""Textures des boissons (verre, reflet, bouchon en liège ou cire rouge), du tonneau, du pressoir
et des icônes d'effet. Version validée par l'auteur (dégradé doux, sans grain).
Usage : python art/textures/drinks.py"""
import random, sys, os
from PIL import Image
ROOT=os.path.join(os.path.dirname(os.path.abspath(__file__)),"..","..","src","main","resources","assets","mcextended","textures")
def out(name):
    """Les textures du tonneau et du pressoir vont dans block/, les boissons dans item/."""
    folder='block' if name.startswith(('fermenting_barrel_','press_')) else 'item'
    os.makedirs(os.path.join(ROOT,folder),exist_ok=True)
    return os.path.join(ROOT,folder,name)
def hx(h,a=255):
    h=h.lstrip('#'); return (int(h[0:2],16),int(h[2:4],16),int(h[4:6],16),a)
SHAPES={
'A':["................","......cccc......","......kcck......",".....oooooo.....","......oeeo......","......oeeo......",".....oeeeeo.....","....ollllllo....","...ollllllllo...","..ollllllllllo..","..ollllllllllo..","..ollllllllllo..","..ollllllllllo..","...ollllllllo...","....oooooooo....","................"],
'B':["................","......cccc......","......kcck......","......oooo......","......oeeo......","......oeeo......","......ollo......",".....ollllo.....","....ollllllo....","....ollllllo....","....ollllllo....","....ollllllo....","....ollllllo....","....ollllllo....","....oooooooo....","................"],
'C':["................","....cccccccc....","....kcccccck....","....oooooooo....","...oeeeeeeeeo...","...ollllllllo...","...ollllllllo...","...ollllllllo...","...ollllllllo...","...ollllllllo...","...ollllllllo...","...ollllllllo...","...ollllllllo...","...ollllllllo...","....oooooooo....","................"],
'D':["................","......cccc......","......kcck......",".....oooooo.....","......oeeo......",".....oeeeeo.....","....ollllllooo..","...ollllllllo.o.","...ollllllllo.o.","...ollllllllo.o.","...ollllllllooo.","...ollllllllo...","...ollllllllo...","....ollllllo....",".....oooooo.....","................"],
}
# reflet du verre (colonne gauche du liquide)
SHINE={'A':[(4,8),(3,9),(3,10),(3,11)],'B':[(5,8),(5,9),(5,10),(5,11)],'C':[(4,5),(4,6),(4,7),(4,8),(4,9)],'D':[(4,7),(4,8),(4,9),(4,10)]}
CORK=[hx('#5E3A1E'),hx('#8A5A30'),hx('#B07A48'),hx('#C8955E')]
WAX=[hx('#4A0A12'),hx('#7A1420'),hx('#A82432'),hx('#C8404C')]
def glass_outline(x,y,shape):
    w=[i for i,c in enumerate(shape[y]) if c=='o']
    mid=7.5
    if y>=13 or (x>mid and y>=7): return hx('#5D8299')
    if x<mid: return hx('#D4ECF4')
    return hx('#9CC2D6')
def mix(a,b):
    return tuple((a[i]+b[i])//2 for i in range(4))
def make(name,shape,pal,seed,extra=None,cork=CORK,alpha=255):
    rnd=random.Random(seed); g=SHAPES[shape]; img=Image.new('RGBA',(16,16),(0,0,0,0)); px=img.load()
    pal=[hx(p,alpha) for p in pal]
    liq=[(x,y) for y in range(16) for x in range(16) if g[y][x]=='l']
    top=min(y for x,y in liq); bot=max(y for x,y in liq)
    for y in range(16):
        for x in range(16):
            c=g[y][x]
            if c=='o': px[x,y]=glass_outline(x,y,g)
            elif c=='e': px[x,y]=(214,236,246,110)
            elif c in 'ck':
                t=1 if c=='k' else 2
                if y==1: t=3 if x<8 else 2
                if rnd.random()<0.12: t=max(0,t-1)
                px[x,y]=cork[t]
            elif c=='l':
                row=[i for i,ch in enumerate(g[y]) if ch=='l']
                xn=(x-row[0])/max(1,len(row)-1); yn=(y-top)/max(1,bot-top)
                ramp=[pal[0],mix(pal[0],pal[1]),pal[1],mix(pal[1],pal[2]),pal[2]]
                v=3.4-2.6*xn-1.4*yn
                t=max(0,min(4,int(round(v))))
                if y==top: t=4 if xn<0.7 else 3
                if y==bot or g[y][x+1]=='o': t=min(t,1)
                if g[y+1][x]=='o' and y!=bot: t=min(t,1)
                px[x,y]=ramp[t]
    for (x,y) in SHINE[shape]:
        if g[y][x]=='l': px[x,y]=pal[3]
    if extra:
        for (x,y,t) in extra:
            px[x,y]=pal[t] if isinstance(t,int) else hx(t)
    img.save(out(name+'.png'))
BUB=lambda pts:[(x,y,3) for x,y in pts]
D=[
('mead','A',['#7A420C','#B86E14','#E39A2E','#FFD27A'],None,CORK),
('berry_liquor','A',['#43091B','#771432','#A82848','#E0708C'],None,CORK),
('nether_liqueur','A',['#4E0808','#8A140E','#C4321A','#FF8A3A'],[(6,10,3),(9,11,3),(7,12,0)],CORK),
('wheat_vodka','B',['#9CB4C0','#BFD5DE','#DDEDF2','#FFFFFF'],[(8,9,0),(7,12,0)],CORK),
('cider','B',['#7E520E','#B8841C','#E2B444','#FFE89A'],BUB([(7,12),(8,10),(7,9)]),CORK),
('glow_wine','B',['#8E3E06','#D8720E','#FFAA30','#FFE6A0'],[(7,9,3),(8,11,3),(6,12,3)],CORK),
('grog','D',['#4A280E','#744016','#A06028','#D49A56'],None,CORK),
('star_sap','A',['#1C2766','#334CB2','#6A88EC','#C8DAFF'],[(7,9,3),(6,10,3),(7,10,3),(8,10,3),(7,11,3),(10,11,2),(5,12,2)],WAX),
('blood_moon','A',['#33040A','#640A12','#9A121C','#E8505A'],[(8,9,3),(9,10,3),(9,11,3),(8,12,3),(7,12,2),(7,9,2)],WAX),
('tracker_eye','A',['#331248','#602884','#9050BA','#D8A2F2'],[(6,10,3),(7,10,3),(8,10,3),(9,10,3),(6,11,3),(9,11,3),(7,11,'#1A0408'),(8,11,'#C8202A'),(6,12,1),(7,12,3),(8,12,3),(9,12,1)],WAX),
('ember_breath','A',['#4E1804','#A63E08','#EC7414','#FFC24A'],[(6,9,3),(9,10,3),(5,11,3),(8,12,3),(10,12,0)],WAX),
('apple_juice','C',['#86741A','#BEA82C','#E2CE54','#FFF4A4'],None,CORK),
('melon_juice','C',['#86122A','#C22E3E','#EA5A60','#FFA09C'],None,CORK),
('golden_carrot_juice','C',['#965006','#D88810','#FFBE22','#FFEE80'],[(8,8,3),(10,11,3)],CORK),
('cactus_lemonade','C',['#4A741C','#74A42E','#A4D058','#E4F8A4'],BUB([(9,12),(10,10),(8,7)]),CORK),
('kelp_milk','C',['#5A866E','#8CB49C','#BEDAC6','#F0FAF0'],[(9,9,0),(10,10,0),(9,11,0)],CORK),
('end_soda','C',['#3A1C56','#6A3896','#A26CCC','#E8C8FF'],BUB([(9,12),(10,10),(8,8),(10,6)]),CORK),
('smoothie','C',['#922A56','#D05686','#F08AAE','#FFCADC'],[(6,7,0),(9,9,0),(10,12,0),(7,11,3),(8,6,3)],CORK),
('chocolate_milk','D',['#4A2A1A','#764830','#A6724C','#D8AC86'],None,CORK),
('hot_chocolate','D',['#2C150A','#522E1A','#7C4E2E','#B08058'],None,CORK),
('coffee','D',['#1C0E06','#382010','#5A3820','#8C6444'],None,CORK),
('herbal_tea','D',['#3A5614','#668622','#96B640','#D0E482'],[(8,9,0),(9,10,0)],CORK),
('glow_infusion','D',['#9C5C16','#E4942C','#FFC068','#FFEEC4'],[(7,9,3),(9,11,3)],CORK),
('honey_syrup','D',['#945406','#D48C0E','#F6BA2C','#FFE48A'],None,CORK),
]
for i,(n,s,p,e,ck) in enumerate(D): make(n,s,p,i*7+3,e,ck)
# ---------- blocs
def noise_fill(px,x0,y0,x1,y1,pal,rnd,base=1,p=0.25):
    for y in range(y0,y1):
        for x in range(x0,x1):
            t=base; r=rnd.random()
            if r<p/2: t=max(0,t-1)
            elif r<p: t=min(len(pal)-1,t+1)
            px[x,y]=pal[t]
WOOD=[hx(c) for c in ['#3A2210','#5A3518','#764822','#91602F','#A8743C']]
IRON=[hx(c) for c in ['#26262B','#43434B','#62626C','#8A8A94']]
def staves(seed,hoops=True):
    rnd=random.Random(seed); img=Image.new('RGBA',(16,16)); px=img.load()
    for s in range(4):
        x0=s*4
        for y in range(16):
            for x in range(x0,x0+4):
                t=2 if x==x0+1 else (1 if x==x0+3 else 2)
                if x==x0: t=0
                r=rnd.random()
                if r<0.05: t=max(1,t-1)
                elif r<0.09: t=min(3,t+1)
                if x==x0: t=0 if rnd.random()<0.8 else 1
                px[x,y]=WOOD[t]
        # noeuds/grain
        gy=rnd.randrange(2,14); px[x0+2,gy]=WOOD[1]; px[x0+2,gy+1]=WOOD[1]
    if hoops:
        for yb in (2,12):
            for x in range(16):
                px[x,yb]=IRON[2]
                px[x,yb+1]=IRON[1]
            for x in (1,9): px[x,yb]=IRON[3]
    return img,px,rnd
img,px,r=staves(11); img.save(out('fermenting_barrel_side.png'))
img,px,r=staves(12)
# robinet
for (x,y,c) in [(7,6,0),(8,6,0),(6,7,0),(7,7,3),(8,7,2),(9,7,0),(6,8,0),(7,8,2),(8,8,1),(9,8,0),(7,9,0),(8,9,1),(8,10,0)]:
    px[x,y]=IRON[c]
px[7,9]=IRON[1]; px[7,10]=hx('#2A1A0C')
img.save(out('fermenting_barrel_front.png'))
def top(open_):
    rnd=random.Random(21 if open_ else 22); img=Image.new('RGBA',(16,16)); px=img.load()
    # cercle de fer extérieur + bout des douelles
    for y in range(16):
        for x in range(16):
            edge=min(x,y,15-x,15-y)
            if edge==0: px[x,y]=IRON[2] if (x==0 or y==0) else IRON[1]
            elif edge==1: px[x,y]=WOOD[3] if (x+y)%4 else WOOD[2]
            elif edge==2: px[x,y]=WOOD[0]
            else:
                if open_:
                    d=min(x,y)-3  # profondeur: ombre en haut à gauche
                    liq=[hx('#2A1408'),hx('#4A2410'),hx('#6A3A18'),hx('#8E5424')]
                    t=1 if (x>4 and y>4) else 0
                    if rnd.random()<0.06: t=min(2,t+1)
                    px[x,y]=liq[t]
                else:
                    # couvercle en planches horizontales
                    row=(y-3)%3
                    t=0 if row==2 else (3 if row==0 else 2)
                    if row!=2:
                        rr=rnd.random()
                        if rr<0.06: t-=1
                    px[x,y]=WOOD[t]
    if open_:
        for (x,y) in [(6,6),(7,6),(9,8),(10,10)]: px[x,y]=hx('#B87634')
    else:
        for (x,y) in [(4,7),(11,7),(4,10),(11,10)]: px[x,y]=IRON[3]
    return img
top(False).save(out('fermenting_barrel_top.png'))
top(True).save(out('fermenting_barrel_top_open.png'))
# pressoir
PW=[hx(c) for c in ['#4A2E16','#6E4724','#8E5E32','#A87442','#C08A52']]
rnd=random.Random(31); img=Image.new('RGBA',(16,16)); px=img.load()
for y in range(16):
    for x in range(16):
        if y%4==3: t=0
        else:
            t=2 if y%4!=0 else 3
            rr=rnd.random()
            if rr<0.06: t-=1
            elif rr<0.1: t=min(4,t+1)
        px[x,y]=PW[t]
for y in range(16):
    for x in ((5 if (y//4)%2 else 11),):
        if y%4!=3: px[x,y]=PW[0]
img.save(out('press_wood.png'))
rnd=random.Random(32); img=Image.new('RGBA',(16,16)); px=img.load()
PULP=[hx(c) for c in ['#3E0E22','#6A1838','#92284A','#B84462','#D8708A']]
noise_fill(px,0,0,16,16,PULP,rnd,base=2,p=0.3)
for (x,y) in [(4,5),(9,4),(6,10),(11,9),(8,7),(5,12)]: px[x,y]=PULP[4]
for (x,y) in [(7,5),(10,11),(4,8)]: px[x,y]=hx('#3E6A1E')
for y in range(16):
    for x in range(16):
        e=min(x,y,15-x,15-y)
        if e<=2:
            px[x,y]=PW[3] if e==2 and (x+y)%2 else (PW[2] if e==2 else (PW[1] if e==1 else PW[0]))
        if e==2 and (x in (2,13)) and y%3==0: px[x,y]=PW[0]
        if e==2 and (y in (2,13)) and x%3==0: px[x,y]=PW[0]
img.save(out('press_top.png'))
rnd=random.Random(33); img=Image.new('RGBA',(16,16)); px=img.load()
noise_fill(px,0,0,16,16,IRON,rnd,base=2,p=0.0)
for y in range(16):
    for x in range(16):
        if y%3==2: px[x,y]=IRON[1]
        elif y%3==0: px[x,y]=IRON[3] if x>1 else IRON[2]
img.save(out('press_metal.png'))

# --- Icônes d'effet (inchangées) ---
def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def grid(text, colors):
    rows = text.strip(chr(10)).split(chr(10))
    size = len(rows)
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == size, (y, row, len(row))
        for x, c in enumerate(row):
            if c != ".":
                image.putpixel((x, y), tuple(colors[c]) + (255,))
    return image


EFFECTS = {
    "warmth": ("""
..................
.........o........
........oro.......
........orro......
.......orrro......
......orrrrro.....
.....orrrrrrro....
....orrrryrrro....
....orrryyrrrro...
...orrryyyyrrro...
...orrryyyyyrro...
...orryywwyyrro...
...orryywwwyrro...
....orryywwyro....
.....orryyyro.....
......oooooo......
..................
..................""", {"o": "7A2412", "r": "E8602A", "y": "F8B23C", "w": "FFF0B4"}),
    "slow_hunger": ("""
..................
..................
..oooooooooooooo..
..orrrrrrrrrrrro..
..orrrkrrrkrrrro..
..orrrrrrrrrrrro..
...orrrkrrrkrro...
...owrrrrrrrrwo...
....ogwrrrrwgo....
....ogGwwwwGgo....
.....oggGGggo.....
......oooooo......
..................
..................
..................
..................
..................
..................""", {"o": "24401C", "r": "E8484C", "k": "4A1418", "w": "E4F0B8", "g": "4E9A3A", "G": "78BE50"}),
    "fizzy": ("""
..................
...........ooo....
..........opppo...
..........opwpo...
....ooo...opppo...
...opppo...ooo....
...opwpo..........
...opppo..........
....ooo..oooo.....
........opppPo....
.......opwwppPo...
.......opwpppPo...
.......oppppPPo...
.......opppPPPo...
........oPPPPo....
.........oooo.....
..................
..................""", {"o": "3A1A52", "p": "B56FD6", "P": "8A48B0", "w": "F4E0FF"}),
}



for name, (text, colors) in EFFECTS.items():
    os.makedirs(os.path.join(ROOT, "mob_effect"), exist_ok=True)
    grid(text, {k: rgb(v) for k, v in colors.items()}).save(os.path.join(ROOT, "mob_effect", name + ".png"))
