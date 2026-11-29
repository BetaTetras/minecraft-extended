# Guide de style : pixel art à la Minecraft

## Sommaire
1. Règles de base
2. Palettes
3. Formes par type d'objet
4. Blocs et minerais
5. Interfaces (UI)
6. Relecture

## 1. Règles de base

- **Taille** : objets et blocs en 16×16. Couche d'armure portée en 64×32. Les écrans d'interface
  utilisent des textures plus grandes (souvent 256×256 avec la zone utile en haut à gauche).
- **Pixels nets** : pas d'anticrénelage, pas de demi-transparence (sauf verre, effets).
  Chaque pixel est entièrement opaque ou entièrement transparent.
- **Lumière en haut à gauche** : reflets sur les bords haut et gauche, ombres en bas et à droite.
  Toutes les textures du mod doivent partager cette convention.
- **Contour** : les objets (pas les blocs) ont un contour d'1 pixel fait de la couleur **la plus
  sombre du matériau**, pas de noir pur. Le noir pur rend la texture « autocollant ».
- **Lisibilité** : à 16 px, la silhouette doit suffire à reconnaître l'objet. Si on hésite en
  regardant la taille réelle, simplifie.
- **Pas de bruit au hasard** : chaque pixel a une raison (forme, ombre, reflet, texture du matériau).
  Les pixels isolés d'une couleur très différente se voient comme des erreurs.

## 2. Palettes

Une palette de matériau = 5 à 7 teintes, du contour à l'éclat :

| Rôle | Usage |
|---|---|
| contour | bord extérieur, la plus sombre |
| ombre | côté bas/droit, creux |
| demi-teinte | transitions |
| principale | la couleur qu'on retient |
| clair | côté haut/gauche |
| reflet | arêtes très éclairées |
| éclat | 1 ou 2 pixels max, souvent blanc ou presque |

**Décalage de teinte (hue shifting)** : ne te contente pas d'assombrir/éclaircir. Les ombres glissent
vers une teinte plus froide (ou plus profonde), les reflets vers une teinte plus chaude/claire.
Exemple rubis : contour bordeaux violacé `#2E0710`, ombre `#6E0E22`, principale `#D21F3E`,
clair `#F0566C`, reflet rosé `#FFB3BE`. Résultat : plus vivant qu'un dégradé de gris teinté.

Palettes de départ :
- Rubis : `#2E0710 #6E0E22 #A8142F #D21F3E #F0566C #FFB3BE #FFFFFF`
- Bois de manche (original, pas celui du bâton vanilla) : `#2B1A0E #4E3219 #74502A #9C7442`
- Métal sombre : `#1C1F26 #353B47 #565E6E #808A9C #B9C2D1`

## 3. Formes par type d'objet

- **Gemme / lingot** : centré, 10 à 12 px de large, facettes indiquées par 2-3 zones de valeurs.
  Donne une taille de gemme propre à chaque matériau (octogone, poire, cabochon…).
- **Outils** : manche en diagonale du bas-gauche vers le haut-droit, 2 px d'épaisseur avec un
  côté clair et un côté sombre. La tête de l'outil occupe le coin haut-droit (environ 7×7).
  La tête porte le matériau ; le manche reste en bois.
- **Épée** : lame en diagonale du bas-gauche au haut-droit, garde perpendiculaire, pommeau en bas-gauche.
  Arête claire d'un côté de la lame, sombre de l'autre.
- **Armure (icônes)** : casque, plastron, jambières et bottes vus de face, centrés, avec le même
  détail distinctif que l'armure portée (gemme, bande…).
- **Nourriture, potions, objets divers** : silhouette simple, 2 ou 3 valeurs, un seul reflet.

## 4. Blocs et minerais

- **Raccord** : un bloc doit se répéter sans couture visible. Vérifie toujours avec
  `Preview.java … --tile bloc.png`.
- **Pas de contour** sur les blocs pleins, et pas de grosse forme centrée (elle forme une grille
  visible quand le bloc est répété).
- **Minerai** : la roche hôte du mod (dessinée ou générée par toi) + 4 à 6 amas de 2 à 5 pixels du
  minéral, chacun avec 1 pixel clair et 1 pixel sombre. Évite les amas collés au bord.
  Pour un minerai de deepslate, la roche est plus sombre et plus « striée » horizontalement.
- **Bloc de matériau** (bloc de rubis…) : surface unie de la couleur principale, biseau clair en haut
  à gauche et sombre en bas à droite, un motif discret propre au matériau.

## 5. Interfaces (UI)

- Reprends l'esprit des écrans vanilla : fond gris clair `#C6C6C6`, bordures en relief (clair en haut
  à gauche, sombre en bas à droite), cases d'inventaire de 18×18 px enfoncées.
- Pour un écran **original**, garde ces repères de lisibilité mais donne-lui une couleur ou un motif de
  bordure propre au thème (ex. cadre rubis pour une table de surenchantement).
- Les icônes d'interface (boutons, onglets) suivent les mêmes règles que les objets : contour,
  lumière en haut à gauche, pixels nets.

## 6. Relecture

Avant de valider une texture, regarde l'aperçu et vérifie :
- [ ] Reconnaissable à taille réelle ?
- [ ] Lumière en haut à gauche, partout ?
- [ ] Contour propre, sans trou ni pixel en trop ?
- [ ] Palette identique aux autres objets du même matériau ?
- [ ] Pour un bloc : aucune couture ni motif répétitif visible en 3×3 ?
- [ ] Un détail qui la distingue clairement de son équivalent vanilla ?
