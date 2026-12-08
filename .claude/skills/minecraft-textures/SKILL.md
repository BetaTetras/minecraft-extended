---
name: minecraft-textures
description: Crée des textures pixel art ORIGINALES pour un mod Minecraft (objets et blocs 16×16, armure portée 64×32, minerais, outils, gemmes, icônes d'interface) en les dessinant sous forme de grilles de caractères rendues en PNG, avec planche d'aperçu pour vérifier le résultat. Utilise ce skill dès qu'il faut dessiner, redessiner, améliorer, décliner (nouvelle couleur, nouveau matériau) ou vérifier une texture du mod, ou remplacer des textures dérivées du jeu vanilla — même si l'utilisateur dit juste « fais-moi un nouvel objet », « ajoute une épée en saphir », « la texture est moche » ou « make a texture / sprite / item icon ».
---

# Textures Minecraft originales

Ce skill sert à produire des textures **dessinées pour le mod**, cohérentes avec le style de Minecraft
mais pas copiées ni recolorées depuis les fichiers de Mojang (ce qui pose problème sur un dépôt public).

Tu « dessines » en écrivant une grille de caractères (un caractère = un pixel, une palette associe
chaque caractère à une couleur), puis un script la transforme en PNG. Tu regardes ensuite le résultat
agrandi et tu corriges. Cette boucle courte est la clé : une texture se juge à l'œil, jamais à l'aveugle.

## Outils (dossier `scripts/`, Java 21 déjà installé)

Lance-les avec le Java du JDK : `"C:/Program Files/Eclipse Adoptium/jdk-21.0.13.10002-hotspot/bin/java"`
(ou `java` s'il est dans le PATH). Chaque script affiche son usage s'il est lancé sans argument.

| Script | Rôle |
|---|---|
| `PixelGrid.java <grille.sprite.txt> <sortie.png>` | Dessine : grille de caractères → PNG |
| `ToGrid.java <entrée.png> <sortie.sprite.txt>` | L'inverse : pour retoucher une texture existante du projet |
| `Preview.java <aperçu.png> [--tile] a.png b.png …` | Planche agrandie sur damier ; `--tile` répète un bloc 3×3 pour voir les coutures |
| `ArmorLayer.java <nom> <dossier equipment> <5 couleurs>` | Génère les 2 couches d'armure portée 64×32 d'un matériau |
| `Recolor.java <entrée> <sortie> <teinte-min> <teinte-max> <teinte-cible> [sat×] [lum×]` | Change la couleur d'une texture (ex. diamant → rubis) |
| `HueStats.java <texture.png> [min] [max]` | Mesure la vraie teinte d'une texture, pour centrer la plage de `Recolor` |
| `OreCompose.java <pierre> <minerai-réf> <pierre-réf> <sortie> <min> <max> <cible> [sat×] [lum×] [--transpose] [--flat]` | Minerai qui se fond dans les mines : pierre vanilla + fragments d'un minerai de référence recolorés |

**Minerais** : l'auteur veut qu'un minerai se fonde dans les mines comme les minerais vanilla. Pars donc
de la vraie pierre hôte (`deepslate.png`, `stone.png`) et ajoute des fragments avec `OreCompose`, plutôt
que de redessiner la roche. `--transpose` change la disposition des fragments sans casser la lumière ;
`--flat` donne une teinte uniforme quand les fragments de référence sont très étalés (le diamant l'est).
Vérifie avec un aperçu « mur de mine » (le minerai entouré de sa pierre) et compare à la redstone et au
diamant pour qu'on ne les confonde pas.

**Recolorer sans surprise** : `Recolor` garde l'écart de chaque pixel par rapport au *centre* de la plage
donnée. Mesure d'abord la teinte avec `HueStats` et centre la plage dessus (diamant ≈ 170° → `150 192`),
sinon le résultat dérive (un rouge qui vire au rose). Pour un rouge vif à partir d'une couleur pâle
comme le diamant, renforce la saturation (`1.3`). Fais toujours 2 ou 3 essais côte à côte avec `Preview`.

Format d'une grille (voir `examples/ruby_gem.sprite.txt`) :

```
# commentaire
palette
.  transparent
o  #2E0710   contour
r  #D21F3E   couleur principale
grid
......oooo......
....oorrrroo....
```

N'utilise pas `#` comme caractère de palette (il sert aux commentaires).

## Méthode

1. **Comprendre l'objet** : quel matériau, quelle rareté, quelle place dans la progression ?
   Un objet rare mérite des reflets plus vifs ; un objet commun reste sobre.
2. **Choisir une palette d'abord** (5 à 7 couleurs par matériau, du contour à l'éclat) en suivant
   `references/style-guide.md`, section *Palettes*. Réutilise la même palette pour tous les objets d'un
   matériau : c'est ce qui rend un set cohérent.
3. **Dessiner la grille** en commençant par la silhouette (contour), puis les ombres, puis les reflets.
   Pour les outils, respecte les conventions de forme du guide (manche en diagonale, etc.).
4. **Rendre et regarder** : `PixelGrid` puis `Preview`, puis lis l'aperçu avec l'outil Read.
   Pose-toi les questions du guide (*Relecture*) : la silhouette se lit-elle à taille réelle ?
   la lumière vient-elle bien d'en haut à gauche ? le contour est-il propre ?
5. **Corriger et recommencer** jusqu'à ce que ce soit propre. Deux ou trois passes, c'est normal.
6. **Ranger les fichiers** aux bons endroits et créer les JSON (modèle, définition d'objet, armure) :
   voir `references/fabric-files.md`.
7. **Vérifier en jeu** si possible : une capture via le test automatique (`gradlew runClientGameTest`)
   montre le rendu réel (armure portée, objet en main, bloc dans le monde).
8. **Montrer le résultat** à l'utilisateur (planche d'aperçu ou capture) avant de passer à la suite.

Garde les fichiers `.sprite.txt` dans le projet, dans `art/textures/` à la racine (même arborescence
que `textures/` : `art/textures/item/ruby.sprite.txt` → `textures/item/ruby.png`). Ce sont les
« sources » des textures, modifiables plus tard ; elles restent hors de `src/` pour ne pas finir
dans le `.jar` du mod.

## Armure portée

La couche d'armure portée (64×32) suit le patron du modèle humanoïde de Minecraft ; il est fastidieux
à dessiner à la main. Commence par `ArmorLayer.java` avec la palette du matériau : il peint les bonnes
faces (casque, plastron, bras, bottes, jambières) avec contours, reflets et une légère texture.
Pour ajouter un détail (gemme sur le plastron, bande dorée, motif), convertis la couche avec
`ToGrid.java`, retouche la grille (repères des faces dans `references/fabric-files.md`), puis rends-la.

## Ce que l'auteur du mod attend (retours déjà reçus)

- **La finition prime** : des outils dessinés à la main mais moins soignés que le vanilla ont été jugés
  « trop brouillon, on dirait qu'un enfant l'a dessiné ». Vise le niveau de détail du vanilla ou mieux.
- **L'équipement d'un matériau** (outils, armure) peut reprendre les textures du diamant recolorées :
  c'est ce que l'auteur a choisi pour le rubis (« fais pas compliqué »). Les dessins originaux restent
  pour ce qui doit être unique : la gemme, le minerai, les blocs, les objets nouveaux.
- **Un objet signature doit être au moins aussi beau que son équivalent vanilla** : facettes nettes,
  dégradés dans chaque facette, arêtes claires, un éclat. Compare-le toujours côte à côte avec le
  vanilla (diamant, émeraude…) dans la même planche `Preview` avant de le montrer.
- **La couleur** : un rouge rubis vif mais pas trop sombre (l'auteur a demandé « légèrement plus clair »).
- **Contour net obligatoire** sur les petits objets (pépites…) : 1 pixel de contour, plus clair en haut à gauche,
  presque noir en bas à droite, intérieur clair avec un reflet, comme les pépites vanilla. Sans contour : « encore pire ».
- **Gemmes brisées = éclats tranchants** (longs éclats en pointe, facettes nettes), pas des petites gemmes rondes.
- **Pas de pixels « décoratifs » isolés** (points blancs d'étoiles) : l'auteur les voit comme des « pixels blancs random ».
- **Un matériau ne doit pas ressembler à un autre** : l'astérite trop grise passait pour de la netherite (rendue plus
  bleutée) ; un minerai qui n'est qu'une texture vanilla retournée est « moche », et un minerai doit avoir un dessus.
- **Ni aplats lisses façon dessin animé, ni grain aléatoire « vieux Minecraft »** : un dégradé doux, sans bruit,
  comme les textures récentes du jeu (retour sur les boissons : « trop lisses » puis « vieux Minecraft »).

## Originalité et droits

- Dessine depuis zéro. Ne recopie pas pixel par pixel une texture vanilla, même pour t'en inspirer.
- `Recolor.java` ne sert qu'à décliner des textures **déjà originales** du projet (ex. rubis → saphir).
  Recolorer une texture de Mojang donne une œuvre dérivée : acceptable pour un usage perso, à éviter
  dans un dépôt public.
- Donne à chaque matériau un détail reconnaissable qui n'existe pas en vanilla (forme de taille de gemme,
  incrustation, motif) : c'est ce qui fait qu'un mod a une identité visuelle.
