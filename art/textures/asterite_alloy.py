import sys,os,colorsys
from PIL import Image
# Dossier de travail : v/ = textures vanilla d'origine, alloy/ = résultats (variable MCEXT_TEX, sinon ~/tex/).
H=os.environ.get('MCEXT_TEX',os.path.expanduser('~/tex/')).rstrip('/')+'/'
# Rampe « alliage » : gris anthracite froid, reflets bleu nuit/violet dans les tons clairs.
RAMP=['0a0a12','171724','252638','35374f','4b4f6e','6d7298','a49ee6']
RAMP=[tuple(int(c[i:i+2],16) for i in (0,2,4)) for c in RAMP]
STAR=(220,230,255)
IRON=[tuple(int(c[i:i+2],16) for i in (0,2,4)) for c in ['2b2b2e','55565b','8a8b90','b9babd','dcdcdc']]
def iron(t):
    f=t*(len(IRON)-1); i=min(int(f),len(IRON)-2); u=f-i
    return tuple(round(IRON[i][k]*(1-u)+IRON[i+1][k]*u) for k in range(3))
def lum(c): return 0.299*c[0]+0.587*c[1]+0.114*c[2]
def ramp(t):
    f=t*(len(RAMP)-1); i=min(int(f),len(RAMP)-2); u=f-i
    return tuple(round(RAMP[i][k]*(1-u)+RAMP[i+1][k]*u) for k in range(3))
def is_handle(c):
    h,s,v=colorsys.rgb_to_hsv(*(x/255 for x in c[:3]))
    return 0.04<h<0.14 and s>0.3
def alloy(src,dst,engrave=0,stars=(),keep_handle=True,gamma=1.0):
    if not os.path.exists(H+src):
        print('absent, ignoré :',src); return
    im=Image.open(H+src).convert('RGBA'); px=im.load(); W,Hh=im.size
    pts=[(x,y) for y in range(Hh) for x in range(W) if px[x,y][3]>0 and not (keep_handle and is_handle(px[x,y]))]
    L=[lum(px[p]) for p in pts]; mn,mx=min(L),max(L)
    out={}
    for p in pts:
        t=((lum(px[p])-mn)/max(1,mx-mn))**gamma
        out[p]=t
    for (x,y),t in out.items():
        c=ramp(t)
        # gravure en lignes croisées (fer météorique) sur les tons moyens
        if engrave and 0.25<t<0.8 and ((x+y)%engrave==0 or (x-y)%engrave==0):
            c=ramp(max(0,t-0.17))
        px[x,y]=c+(px[x,y][3],)
    hp=[(x,y) for y in range(Hh) for x in range(W) if px[x,y][3]>0 and keep_handle and is_handle(px[x,y])]
    if hp:
        HL=[lum(px[p]) for p in hp]; a,b=min(HL),max(HL)
        for p in hp:
            px[p]=iron((lum(px[p])-a)/max(1,b-a))+(px[p][3],)
    for (x,y) in stars:
        if (x,y) in out: px[x,y]=STAR+(255,)
    im.save(H+'alloy/'+dst)
T='v/diamond_'
alloy(T+'sword.png','asterite_sword.png',stars=[(9,5)])
alloy(T+'pickaxe.png','asterite_pickaxe.png',stars=[(6,3)])
alloy(T+'axe.png','asterite_axe.png',stars=[(8,4)])
alloy(T+'shovel.png','asterite_shovel.png',stars=[(11,3)])
alloy(T+'hoe.png','asterite_hoe.png',stars=[(7,3)])
alloy(T+'helmet.png','asterite_helmet.png',engrave=4,stars=[(5,5)])
alloy(T+'chestplate.png','asterite_chestplate.png',engrave=4,stars=[(5,6),(10,10)])
alloy(T+'leggings.png','asterite_leggings.png',engrave=4,stars=[(5,4)])
alloy(T+'boots.png','asterite_boots.png',engrave=4,stars=[(4,9)])
alloy('v/iron_ingot.png','asterite_ingot.png',engrave=4,stars=[(6,7),(10,9)],keep_handle=False)
alloy('v/netherite_scrap.png','asterite_fragment.png',engrave=0,stars=[(7,6)],keep_handle=False)
alloy('v/diamond_layer.png','asterite_layer.png',engrave=4,stars=[(21,24),(9,3)],keep_handle=False)
alloy('v/diamond_leggings_layer.png','asterite_leggings_layer.png',engrave=4,stars=[(5,23)],keep_handle=False)
alloy('v/ancient_debris_side.png','asterite_ore.png',engrave=5,stars=[(3,3),(12,6),(6,12)],keep_handle=False,gamma=1.25)
alloy(T+'spear.png','asterite_spear.png',stars=[(11,4)])
alloy(T+'spear_in_hand.png','asterite_spear_in_hand.png',stars=[(23,7)])
alloy('v/iron_nugget.png','asterite_nugget.png',stars=[(8,6)],keep_handle=False)

# Lanterne d'étoile : la lanterne de Minecraft avec un cadre en astérite et une flamme d'étoile (blanc bleuté).
FLAME=[tuple(int(c[i:i+2],16) for i in (0,2,4)) for c in ['2c3a8c','5a72e0','9fb4ff','d8e2ff','ffffff']]
def star_lantern(src,dst):
    if not os.path.exists(H+src):
        print('absent, ignoré :',src); return
    im=Image.open(H+src).convert('RGBA'); px=im.load(); W,Hh=im.size
    pts=[(x,y) for y in range(Hh) for x in range(W) if px[x,y][3]>0]
    def warm(c):
        h,s,v=colorsys.rgb_to_hsv(*(x/255 for x in c[:3]))
        return s>0.25 and (h<0.2 or h>0.95)
    fl=[p for p in pts if warm(px[p])]; mt=[p for p in pts if not warm(px[p])]
    for group,ramp_f in ((fl,lambda t:FLAME[min(4,round(t*4))]),(mt,ramp)):
        if not group: continue
        L=[lum(px[p]) for p in group]; a,b=min(L),max(L)
        for p,l in zip(group,L):
            px[p]=ramp_f((l-a)/max(1,b-a))+(px[p][3],)
    im.save(H+'alloy/'+dst)
star_lantern('v/lantern_block.png','star_lantern_block.png')
star_lantern('v/lantern.png','star_lantern.png')
