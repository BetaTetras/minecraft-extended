# Minecraft Extended

Mod Fabric pour Minecraft **1.21.11** qui prolonge la durée de vie du jeu.
Version actuelle : **0.32.0 : le Chevalier déchu et le renforcement (boissons retirées)** (en plus des cloches de défi, de la marmite et des soupes, de l'orbe d'âme, des lances, des flèches en matériaux et de la lanterne d'étoile, des météorites et de l'astérite, du Dévoreur des Profondeurs, de la table d’enchantement en rubis et ses enchantements, du rubis, des élites, ennemis jurés et événements aléatoires).
Résumé de toutes les versions : [CHANGELOG.md](CHANGELOG.md).

## Un mod entièrement codé par une IA

Ce mod a été **entièrement réalisé par Claude** (Opus 5.5, d'Anthropic, via Claude Code) :
le code Java, les ressources, les textures, les tests automatiques en jeu et cette documentation.

J'ai lancé ce projet pour **voir de quoi une IA est capable** sur un vrai projet, de A à Z.
Mon rôle : proposer les idées et faire les choix de game design (ce que je gardais, ce que je retirais
parce que c'était « trop gadget », ce que je voulais plus dur ou plus rare…).
Claude s'est occupé de tout le reste : installer Java, monter le projet Fabric, écrire le code,
compiler, et vérifier chaque fonctionnalité **directement dans le jeu** grâce à des tests automatiques
qui lancent Minecraft, créent un monde, font apparaître les mobs et prennent des captures d'écran.

## Le rubis

Une ressource **plus rare que le diamant**, entre le diamant et la netherite.

### Où le trouver

**Uniquement dans la deepslate, sur les parois des grandes grottes** (au moins ~120 blocs d'air autour).
Jamais dans la roche pleine ni dans les tunnels étroits : il faut explorer les grandes cavernes sous la couche 0.
Petits filons de 1 ou 2 blocs, environ un filon tous les 9 chunks de grottes. Il faut une **pioche en diamant** (ou mieux) ;
Fortune et Toucher de soie fonctionnent comme sur le diamant. Le minerai se fond aussi au four.

### Comparaison

| | Diamant | **Rubis** | Netherite |
|---|---|---|---|
| Protection (armure complète) | 20 | **20** | 20 |
| Solidité (armure complète) | 8 | **10** | 12 |
| Résistance au recul | — | **—** | 40 % |
| Durabilité (plastron) | 528 | **560** | 592 |
| Enchantabilité de l'armure | 10 | **25** (meilleurs enchantements) | 15 |
| Bonus de force | — | **+0,75 dégât par pièce (+3 avec l'armure complète, comme Force I)** | — |
| Immunité au feu / lave | non | **non** | oui |
| Durabilité des outils | 1561 | **1800** | 2031 |
| Vitesse de minage | 8 | **10** | 9 |
| Deepslate (sans enchantement) | 0,6 s | **instantané** (deepslate, deepslate taillée, tuf) | 0,5 s |
| Dégâts de l'épée | 7 | **7,5** | 8 |

### Fabrication
Mêmes recettes que le diamant (bâtons + rubis) pour l'épée, la pioche, la hache, la pelle, la houe et les 4 pièces d'armure.
9 rubis = 1 bloc de rubis (et inversement).

## La table d'enchantement en rubis

**Fabrication** : la recette de la table normale, avec **2 rubis** à la place des 2 diamants.

Elle marche comme la table du jeu (3 propositions au hasard, niveaux d'expérience, bibliothèques), mais :

- elle se paie en **éclats d'écho** (1, 2 ou 3 selon la proposition) au lieu du lapis ;
- elle ne propose **que les nouveaux enchantements** ; la table normale ne les donne jamais.

Nyctalope, Rapidité, Résonance, Traque, Envol, Chargement, Parade, Mineur de veine, Discrétion, Lien d’âme, Long bras, Méga saut, Légèreté, Air chaud, Lancée, Givre, Gourmet, Photosynthèse, Affinité aérienne, Monolithe, Prémonition, Pêche au trésor, Atterrissage en douceur, Collectionneur, Gourmandise, Absorption et Contre nature se trouvent aussi **ailleurs** : butin (coffres, pêche),
livres des bibliothécaires et équipement enchanté vendu par les villageois. Les autres ne viennent que
de la table en rubis.

| Enchantement | Objet | Niveaux | Effet |
|---|---|---|---|
| Vampirisme | Épée | I à III | Soigne ½, 1 ou 1 ½ cœur par monstre ou animal tué |
| Fonderie | Pioche | I à III | Minerais déjà cuits : I cuivre et fer, II ajoute l'or, III les débris antiques |
| Aura de glace | Épée | I à II | Gèle et ralentit l'ennemi (3 ou 6 s) |
| Venin | Épée | I à II | Empoisonne l'ennemi (3 ou 6 s) ; sans effet sur les morts-vivants |
| Exécution | Hache | I à III | +25, +50 ou +75 % de dégâts sur un ennemi sous 30 % de sa vie |
| Ricochet | Arc, arbalète, trident | I à III | Rebondit sur 1, 2 ou 3 autres monstres à moins de 8 blocs ; chaque rebond fait 75 % du coup précédent. Le trident enchaîne lui-même les cibles, puis tombe ou revient (Loyauté). Une seule chaîne par flèche avec Perforation |
| Magnétisme | Pioche, hache, pelle, houe | I | Les objets des blocs cassés vont dans l'inventaire, l'expérience arrive sur toi |
| Excavation | Pelle | I | Creuse en 3×3 face au bloc visé. Accroupi : un seul bloc. 1 durabilité par bloc |
| Timber | Hache | I à III | Coupe jusqu'à 16, 48 ou 128 bûches de l'arbre. Seulement les vrais arbres (feuilles naturelles). Accroupi : une seule bûche. 1 durabilité par bûche |
| Green Hand | Houe | I à III | Clic droit sur une culture mûre : récolte et replante en 3×3, 5×5 ou 7×7. Une graine par plant, 1 durabilité par plant |
| Second souffle | Plastron | I à III | Un coup mortel te laisse avec 1, 2 ou 3 cœurs. Coûte 25 % de la durabilité maximale (s'il en reste moins, pas de sauvetage), recharge de 5 minutes. Passe avant le totem d'immortalité. Rien contre le vide ni /kill |
| Bourrasque | Bottes | I | Un second saut en l'air, qui efface jusqu'à 20 blocs de chute. Inactif avec des élytres |
| Nyctalope | Casque | I | Vision nocturne permanente ; la touche **N** (modifiable) l'allume ou l'éteint |
| Rapidité | Jambières | I à III | Vitesse +7, +14 ou +20 % |
| Résonance | Casque | I à III | Accroupi et immobile 2 s : les monstres à 12, 18 ou 24 blocs brillent 3 s à travers les murs (visibles par tous). Recharge de 15 s |
| Traque | Arc, arbalète | I à III | La cible touchée brille 6 s et subit +10, +20 ou +30 % de dégâts de toutes les attaques suivantes. Une seule cible par tireur |
| Envol | Élytres | I à III | Accroupi au sol 1 s puis saut : propulsion d'environ 15, 25 ou 35 blocs, les élytres s'ouvrent en haut. Coûte 30 de durabilité (Solidité n'y change rien), recharge de 5 s |
| Chargement | Épée | I à III | Maintiens le **clic droit** puis relâche. Un palier toutes les 0,5 s, un par niveau : dégâts ×1,5, ×1,75 puis ×2. L'arme descend régulièrement et un son marque chaque palier. Ralenti de moitié ; un coup reçu annule. L'épée prend le clic droit (pas de bouclier dans l'autre main), sauf sur les coffres, portes et villageois |
| Parade | Bouclier | I à II | Bloquer dans les premiers 0,15 s où le bouclier protège : un projectile repart vers son tireur, un attaquant au contact est étourdi 1 ou 2 s (moitié moins pour les boss) |
| Mineur de veine | Pioche | I à III | Casser un minerai casse jusqu'à 8, 16 ou 32 blocs du même minerai qui se touchent (pierre et ardoise des abîmes ensemble). Accroupi : un seul bloc. 1 durabilité par bloc. Rien avec une pioche trop faible pour ce minerai |
| Discrétion | Jambières | I à III | Les monstres te repèrent de 20, 35 ou 50 % moins loin. Frapper annule l'effet 5 s. Sans effet sur le Warden et sur les ennemis jurés |
| Lien d'âme | Tout objet avec une durabilité | I | L'objet reste avec toi à la mort, l'ennemi juré ne peut pas le voler. Chaque mort retire 25 % de la durabilité maximale ; s'il en reste moins, l'objet tombe à 1 sans casser. Sans coût si `keep_inventory` est activé |
| Long bras | Pioche, pelle, hache | I à III | +1, +2 ou +3 blocs de portée **pour miner seulement** : au-delà de la portée normale, on ne pose rien et on n’ouvre rien |
| Méga saut | Bottes | I à II | Accroupi au sol 3 s (petites particules, puis un son), puis saut : environ 2 ou 3 blocs plus haut qu’un saut normal (3,25 ou 4,25 blocs). Pas de dégâts de chute tant qu’on ne retombe pas plus bas que le point de départ. Recharge de 10 s. Si les élytres ont Envol prêt, c’est Envol qui part |
| Légèreté | Épée, hache | I à III | Vitesse d’attaque +10, +20 ou +30 % |
| Air chaud | Élytres | I à III | En vol plané, s’accroupir donne une poussée comme une fusée de durée 1, 2 ou 3 (sans fusée ni explosion), avec le bruit d’une boule de feu de blaze et une traînée de flammes. Recharge de 5 minutes |
| Lancée | Épée, hache, lance | I à III | **Accroupi, maintiens le clic droit puis relâche**, comme un arc : l’arme se lève en arrière comme un trident et tu es ralenti. La puissance (vitesse et portée) monte jusqu’à environ 1 s de charge ; sous 0,25 s, rien ne part. Se relever annule. Une lance vole bien droite, pointe en avant ; une épée ou une hache tournoie, puis se plante pointe en avant. L’arme est dessinée une seule fois, tournée vers toi autour de son axe de vol. L’arme lancée fait les dégâts d’un coup normal et coûte 3 de durabilité. I : elle se plante là où elle tombe, seul le lanceur peut la ramasser (comme un trident). II : en plus, les enchantements de l’arme touchent la cible (Tranchant, Aura de feu, Aura de glace, Venin, Exécution, Vampirisme…). III : comme II, et l’arme revient seule comme un trident avec Loyauté. Jamais perdue : dans le vide ou la lave, elle revient dans l’inventaire, et elle ne disparaît pas avec le temps |
| Givre | Arc, arbalète | I à II | Les flèches gèlent et ralentissent la cible 3 ou 6 s, comme Aura de glace |
| Gourmet | Casque | I à III | La nourriture rassasie +20, +40 ou +60 % (faim et saturation) |
| Photosynthèse | Tout objet avec une durabilité | I | L’objet tenu ou porté se répare de 1 point par seconde, sous le ciel, en plein jour et sans pluie. Les élytres ne se réparent pas pendant le vol plané (seulement au sol ou en marchant) |
| Affinité aérienne | Élytres | I à III | Environ +10, +20 ou +30 % de vitesse en vol plané (le vol est un peu moins freiné : la vitesse monte en douceur) |
| Monolithe | Toutes les pièces d’armure | I à III | Accroupi : −15, −30 ou −45 % de dégâts reçus. Les pièces s’additionnent, **plafond de 60 %**. Rien contre le vide ni /kill |
| Prémonition | Arc, arbalète | I | Arc bandé ou arbalète chargée en main : le monstre que toucherait la flèche a un **contour rouge**, visible par toi seul. Avec Contre nature, la trajectoire prévue est droite |
| Pêche au trésor | Canne à pêche | I à III | 5, 10 ou 15 % de chance que la prise soit remplacée par un trésor du mod : rubis, éclat d’écho ou livre d’un enchantement de la table en rubis (un tiers de chance chacun). Chaque trésor use la canne de 5 points en plus |
| Atterrissage en douceur | Élytres | I à III | −25, −50 ou −75 % des dégâts quand on percute un mur en vol. Les chutes normales ne changent pas |
| Collectionneur | Épée, hache, arc, arbalète, trident, lance | I | Le butin d’un mob tué avec cette arme va dans l’inventaire (ce qui ne rentre pas tombe au sol) et son expérience arrive directement |
| Gourmandise | Plastron | I à II | Blessé, chaque point d’expérience ramassé soigne ¼ ou ½ cœur au lieu d’aller dans la barre (cette expérience est perdue). À vie pleine, l’expérience va dans la barre |
| Absorption | Plastron | I à III | Les explosions font 40, 60 ou 80 % de dégâts en moins et chargent le plastron (étincelles et son). Au prochain coup reçu dans les 30 s, une onde part : fort recul et 4, 6 ou 8 dégâts aux créatures à moins de 4 blocs, sans te blesser ni casser de blocs |
| Contre nature | Arc | I | Les flèches vont tout droit, sans gravité, sur 40 blocs, puis retombent normalement. −15 % de dégâts |

**Temps de recharge** (Second souffle, Résonance, Envol, Méga saut, Air chaud) : passe la souris sur l'objet pour voir le temps
restant ; une barre bleue se remplit aussi sur son icône.

### Incompatibilités

| Enchantement | Ne va pas avec |
|---|---|
| Fonderie | Toucher de soie, Fortune |
| Aura de glace, Venin | l'un l'autre, Aura de feu |
| Vampirisme | Affilage |
| Exécution | Tranchant, Châtiment, Fléau des arthropodes |
| Ricochet | Infinité, Tir multiple |
| Second souffle | Les 4 Protections (dont feu, explosions, projectiles) |
| Bourrasque | Chute amortie |
| Nyctalope | Apnée, Résonance |
| Rapidité | Furtivité rapide |
| Traque | Ricochet |
| Chargement | Affilage |
| Mineur de veine | Fonderie |
| Discrétion | Rapidité |
| Lien d'âme | Raccommodage |
| Long bras | Mineur de veine, Excavation, Timber |
| Méga saut | Bourrasque, Chute amortie |
| Légèreté | Chargement, Exécution, Affilage |
| Air chaud | Envol (reste compatible avec Raccommodage) |
| Lancée | Chargement, Légèreté |
| Givre | Flamme, Ricochet |
| Gourmet | Nyctalope |
| Photosynthèse | Raccommodage |
| Affinité aérienne | rien (va avec Envol et Air chaud) |
| Monolithe | Les 4 Protections, Rapidité |
| Prémonition | Traque (va avec Contre nature) |
| Pêche au trésor | Chance de la mer |
| Atterrissage en douceur | Affinité aérienne |
| Collectionneur | Lancée |
| Gourmandise | Raccommodage, Absorption |
| Absorption | Protection contre les explosions, Second souffle, Gourmandise |
| Contre nature | Tir multiple (reste compatible avec Prémonition) |

### Malédictions

On ne les trouve **que dans le butin** (coffres, pêche) : jamais à la table en rubis ni chez les villageois.
Comme les malédictions du jeu, elles s’affichent en rouge et la meule ne les retire pas. Elles vont avec tout.

| Malédiction | Objet | Effet |
|---|---|---|
| Malédiction de fragilité | Tout objet avec une durabilité | L’objet s’use 2 fois plus vite |
| Malédiction d’instabilité | Tout objet avec une durabilité | L’objet ne s’use jamais, mais chaque utilisation qui l’aurait usé a 1 chance sur 100 de le casser d’un coup |

## Les mobs élites

Quand un monstre hostile apparaît (naturellement, dans une structure, pendant un raid ou une patrouille),
il a une chance de devenir **élite**. Les spawners, œufs et commandes ne donnent jamais d'élite.

### Les 6 rangs

| Rang      | PV     | Dégâts | Vitesse | Armure | Taille | Traits | Apparaît dès la menace |
|-----------|--------|--------|---------|--------|--------|--------|------------------------|
| Charbon   | +20 %  | +10 %  | -       | +1     | ×1.00  | 0      | 0                      |
| Cuivre    | +40 %  | +20 %  | +3 %    | +2     | ×1.00  | 0      | 8                      |
| Fer       | +75 %  | +35 %  | +5 %    | +3     | ×1.05  | 1      | 18                     |
| Or        | +125 % | +50 %  | +8 %    | +4     | ×1.10  | 1      | 30                     |
| Diamant   | +200 % | +80 %  | +12 %   | +6     | ×1.15  | 2      | 45                     |
| Netherite | +350 % | +120 % | +15 %   | +8     | ×1.30  | 3      | 60                     |

- Les zombies, squelettes et piglins portent un **casque du matériau de leur rang**.
- Au-dessus d'un élite, seule une **icône à la couleur de son rang** s'affiche : ◆, ou ☠ pour un ennemi juré. Ses traits se découvrent en combat.
- Or, Diamant et Netherite émettent des **particules**.
- Les élites **Netherite** ont une **boss bar**, sont immunisés au feu et déclenchent une alerte quand tu t'approches.
- Le bonus de dégâts s'applique aussi aux **flèches** et aux **explosions** (squelettes, creepers, ghasts…).

### Les traits (rang Fer et plus)

| Trait        | Effet                                                        |
|--------------|--------------------------------------------------------------|
| Vampirique   | Se soigne de 50 % des dégâts infligés                        |
| Explosif     | Explose 1,5 s après sa mort (ne casse pas les blocs)         |
| Enflammé     | Met le feu à ses cibles                                      |
| Glacial      | Lenteur II sur ses cibles                                    |
| Toxique      | Poison (Wither à partir du rang Diamant)                     |
| Invocateur   | Appelle 2 renforts, jusqu'à 3 fois                           |
| Téléporteur  | Se téléporte à côté de toi si tu t'éloignes                  |
| Épineux      | Renvoie 30 % des dégâts de mêlée                             |
| Régénérant   | Régénère 2 % de ses PV max par seconde                       |
| Rapide       | +30 % de vitesse                                             |
| Blindé       | +6 armure, +50 % de résistance au recul                      |

### La menace : la difficulté qui monte avec le temps

La menace va de 0 à 100. Plus elle est haute, plus les élites sont fréquents (4 % → 25 % des monstres)
et plus les hauts rangs sont probables.

| Source                                                      | Bonus         |
|-------------------------------------------------------------|---------------|
| Jours écoulés dans le monde                                 | +1,25 / jour (max +35) |
| Difficulté régionale (temps passé dans la zone)             | jusqu'à +15   |
| Dimension                                                   | Nether +10, End +20 |
| Joueur le plus proche : est allé dans le Nether             | +5            |
| … a miné du diamant                                         | +5            |
| … a tué l'Ender Dragon                                      | +15           |
| … a construit une balise                                    | +5            |
| Difficulté du jeu                                           | Facile −10, Difficile +10 |

En gros : les élites Netherite deviennent possibles dans le Nether vers la fin du mid-game,
et partout après l'Ender Dragon.

### Butin

Uniquement si un joueur porte le coup fatal : XP bonus + butin du matériau du rang
(charbon, cuivre, fer, or, diamant, débris de netherite) et parfois des pommes dorées.

## Évolution : les élites montent en rang

Les élites gagnent des **points d'évolution (PE)**. Quand ils en ont assez, ils passent au rang suivant
(effet de totem, son) : nouvelles stats, nouveau casque, traits en plus, soin complet.

| Source                         | PE   |
|--------------------------------|------|
| Dévorer du charbon, du cuivre, du quartz | 1 |
| Dévorer du fer, du lapis, de la redstone | 2 |
| Dévorer de l'or                | 3    |
| Dévorer de l'émeraude          | 5    |
| Dévorer du diamant             | 8    |
| Dévorer des débris antiques    | 12   |
| Tuer un villageois             | 5    |
| Tuer un golem de fer           | 8    |
| **Tuer un joueur**             | +1 rang direct |

PE nécessaires : Charbon→Cuivre 10, Cuivre→Fer 20, Fer→Or 30, Or→Diamant 40, Diamant→Netherite 50.
Un élite dévore le minerai à moins de 2 blocs de lui (toutes les 2 secondes), même à travers la roche.
Désactivé si la règle `mob_griefing` est sur `false`.
**Conseil : nettoie les grottes avant que les élites ne mangent tes diamants.**

## Les ennemis jurés

Quand un monstre te tue, il devient ton **ennemi juré** :
- il **ramasse tout ton équipement**. Les zombies, squelettes et piglins enfilent ton armure ; les zombies prennent ton épée ou ta hache, les squelettes ton arc ;
- il **monte d'un rang** et a une **boss bar violette** ;
- il **ne disparaît plus** et ne brûle plus au soleil ;
- quand il te revoit, **il rugit** pour te narguer ;
- le tuer **rend tout ton butin**, plus un **trophée** (sa tête) ;
- s'il te tue encore, il monte encore de rang… et garde aussi ce nouveau butin.

Si la règle `keep_inventory` est activée, il ne vole rien mais devient quand même ton ennemi juré.

## Météorites et astérite

### Pluie d'étoiles filantes

Événement à part : **10 % de chance à chaque tombée d'une nuit claire** (sans pluie), à partir du 3e jour,
sans condition de menace. Ce n'est pas un combat : il ne prend pas la place d'une horde ou d'un siège,
et il touche toute la dimension. Toute la nuit, des étoiles filantes traversent le ciel (boss bar bleue
jusqu'à l'aube).

**Une pluie sur 4**, une **vraie météorite** tombe (environ une fois tous les 40 jours de jeu) :
- une boule de feu descend du ciel pendant 5 secondes (annoncée par un son, à toi de la repérer) ;
- elle s'écrase **entre 40 et 80 blocs du joueur**, jamais dans l'eau, jamais à moins de 48 blocs de son lit,
  jamais dans un village ;
- l'impact est une **explosion** (puissance 5, un peu moins qu'un creeper chargé) ;
- il reste une **boule d'environ 9 blocs de large**, à moitié enfoncée : surtout de la **roche météorique**,
  un peu de **roche météorique brûlante** (éclaire et brûle comme le magma), de basalte, d'obsidienne et
  quelques minerais de fer, avec quelques flammes autour ;
- **une météorite sur 3 est vide**. Les autres cachent **2 à 4 minerais d'astérite au cœur** : il faut creuser ;
- une **colonne de fumée** la signale jusqu'à l'aube.

### L'astérite

- **Minerai d'astérite** : pioche en diamant minimum, très dur et résistant aux explosions (comme les débris
  antiques). Donne **2 fragments d'astérite** (Toucher de soie : le minerai lui-même ; Fortune sans effet).
- **Lingot d'astérite** = 4 fragments + 4 lingots d'or (comme la netherite).
- **Modèle d'amélioration en astérite** : **12 % de chance dans chaque coffre de cité de l'End**. Se copie
  comme celui de la netherite : modèle + pierre de l'End + 7 diamants = 2 modèles.
- **Fabrication** : à la table de forge, modèle + pièce **en diamant** + 1 lingot d'astérite.
  Le set complet (5 outils + 4 pièces d'armure) coûte 9 lingots, soit 36 fragments.
- Tout l'équipement en astérite (et les fragments, lingots, minerai) **ne brûle pas** dans la lave.

| | Rubis | **Astérite** | Netherite |
|---|---|---|---|
| Protection (armure complète) | 20 | **20** | 20 |
| Solidité (armure complète) | 10 | **11** | 12 |
| Résistance au recul | — | **20 %** | 40 % |
| Durabilité (plastron) | 560 | **576** | 592 |
| Enchantabilité de l'armure | 25 | **15** | 15 |
| Bonus | +3 dégâts (armure complète) | **armure complète : insensible au feu et à la lave ; casque : vue claire sous la lave** | — |
| Durabilité des outils | 1800 | **2500** (les plus solides) | 2031 |
| Vitesse de minage | 10 | **10** | 9 |
| Dégâts de l'épée / de la hache | 7,5 / 9,5 | **9 / 10** | 8 / 10 |

**Insensible au feu** : avec les 4 pièces, aucun dégât de lave, de feu, de blocs en feu, de flèches enflammées
ni de boules de feu, et on ne prend pas feu. **Le casque seul** permet de voir clair sous la lave
(comme un spectateur), sans protéger de la chaleur.

### Lanterne d'étoile

Une lanterne (posée ou suspendue) qui éclaire au maximum (15) et **empêche les monstres d'apparaître tout seuls
dans un rayon de 64 blocs** à l'horizontale, sur toute la hauteur du monde. Les monstres qui arrivent à pied,
les cages à monstres, les patrouilles et les événements du mod (hordes, siège, lune de sang…) ne sont pas bloqués.

Recette (chère : 16 fragments d'astérite et une étoile du Nether) :

```
Lingot d'astérite | Verre             | Lingot d'astérite
Verre             | Étoile du Nether  | Verre
Lingot d'astérite | Verre             | Lingot d'astérite
```

## Orbe d'âme

Un objet pour **transporter un mob** : clic droit sur lui pour le garder dans l'orbe, clic droit sur un bloc pour le
relâcher. Il garde toutes ses données : vie, nom, métier et échanges des villageois, propriétaire, inventaire…

- **Un seul mob à la fois**, et seulement un mob paisible, ou neutre s'il n'est pas en colère (loup, abeille, golem…).
  Impossible avec les monstres (Enderman et araignées compris), les boss, les élites et l'animal apprivoisé d'un autre joueur.
- **Fragile** : elle se brise après 8 mobs relâchés (jamais avec un mob dedans). Vide, deux orbes abîmées se réparent ensemble.
- Un villageois capturé quitte son lit et son poste de travail, mais **son métier et ses échanges sont fixés**.

```
Éclat d'améthyste | Verre             | Éclat d'améthyste
Verre             | Perle de l'Ender  | Verre
Éclat d'améthyste | Sable des âmes    | Éclat d'améthyste
```

## Générateur récupérable et élixir d'éveil

Un générateur de monstres (dans un donjon, une mine abandonnée, une forteresse…) cassé avec une **pioche Toucher de
soie** tombe en **cage récupérée**. Elle garde son monstre, **fixé pour toujours** : un œuf d'apparition ne le change pas.
Sans Toucher de soie, le générateur se casse comme d'habitude (expérience, rien d'autre).

- **Réserve** : une cage reposée démarre **vide** (0) et contient au plus **500** apparitions. Chaque monstre apparu
  retire 1. À 0, plus rien n'apparaît. Les générateurs naturels (jamais récupérés) restent **infinis**.
- Une cage fonctionne comme un générateur vanilla (joueur à moins de 16 blocs, 4 essais par vague, 6 monstres au
  plus autour). Ses monstres ne deviennent **jamais élites**.
- La réserve, le monstre et la couleur du dernier élixir **restent dans l'objet** quand on casse la cage au Toucher de soie.
  Cassée sans Toucher de soie, la cage est perdue (de l'expérience, comme un générateur vanilla).
- **Clic droit main vide** : « Réserve : X / 500 » dans la barre d'action.
- **À voir** : tant qu'il reste de la réserve, flammes normales et particules de la couleur du dernier élixir qui montent
  en spirale (moins nombreuses quand la réserve baisse ; sous 20 % elles clignotent et le monstre tourne 2,5 fois moins
  vite). Vide : plus de flammes, un peu de fumée grise, le monstre ne tourne plus, la cage devient sombre et rouillée,
  avec un son de balise qui s'éteint au moment où elle se vide.

### Élixir d'éveil

Une potion d'alambic, dans la fiole des potions normales. Clic droit sur une cage récupérée : la réserve monte
(500 au plus), on récupère une fiole vide, avec une gerbe de particules de sa couleur et le son du verre qui se vide.
Sur une cage pleine, l'élixir n'est pas versé. Sans effet sur un générateur naturel. **Il ne se boit pas** et n'existe
pas en version jetable ou persistante.

| Élixir | Recette (alambic) | Recharge | Couleur |
|---|---|---|---|
| I (nom blanc) | potion étrange + éclat d'améthyste | +50 | violet améthyste |
| II (nom jaune) | élixir I + larme de ghast | +150 | blanc nacré bleuté |
| III (nom violet clair) | élixir II + souffle du dragon | +500 | magenta profond |

## Le renforcement

Une **enclume en netherite** (table de forge : modèle d'amélioration en netherite + enclume + lingot de netherite)
permet de **renforcer** un objet : clic droit dessus, puis l'objet à gauche et **1 unité de son matériau** au milieu.
**Pur hasard** : rien ne permet d'améliorer ses chances, et le résultat affiché ne montre rien. Le tirage se fait au
moment où on prend l'objet (on paye alors le matériau et l'XP), et **chaque essai remplace tout** l'ancien renforcement.

- **Tous les objets qui ont de la durabilité.** Matériau : celui qui répare l'objet à l'enclume ; sinon celui de sa recette
  (ficelle pour l'arc, l'arbalète et les cannes ; membrane de phantom pour les élytres ; éclat de prismarine pour le trident ;
  lingot de fer pour les cisailles et le briquet ; lingot de cuivre pour le pinceau ; éclat d'améthyste pour l'orbe d'âme).
- **Coût en XP** : fer, chaîne, or et cuivre 3 niveaux ; diamant 5 ; rubis et astérite 8 ; netherite 10 ; le reste
  (bois, pierre, cuir, ficelle…) 2. Gratuit en créatif.
- **Sons et particules** (seulement pour le plaisir, le tirage est déjà fait) : deux coups d'enclume avec des étincelles,
  puis un troisième qui annonce le grade, entendu par les joueurs autour :
  Raté : l'enclume craque, l'objet « se brise », pschitt et nuage de fumée (ton grave) ;
  Commun : un coup clair et quelques particules grises ; Rare : carillon d'améthyste et gerbe bleue ;
  Épique : son de table d'enchantement et tourbillon violet ; Légendaire : montée de niveau, cloche et gerbe dorée ;
  Originelle : coup grave, balise, anneau rouge et flammes ; Unique : défi réussi, feu d'artifice (sans dégâts) et
  spirale arc-en-ciel.
- **Fenêtre** : l'objet en haut, le matériau en dessous, et la grande case résultat où l'objet est grisé sous un « ? »
  (rien n'est montré à l'avance). Le coût est en vert, en rouge s'il manque de l'XP.
- **Infobulle** : les stats sont additionnées, une seule ligne par attribut (ex. épée en diamant + Massacreur
  + Émoussé : « 11 Dégâts d'attaque »). Les effets restent listés sous « Renforcement : ».
- Un objet renforcé puis amélioré à la table de forge **garde son renforcement** (appliqué sur ses nouvelles valeurs).

### Grades

| Grade | Chance | Icône | Bonus commun / rare / épique / légendaire |
|---|---|---|---|
| Raté | 30 % | — (texte gris foncé) | seulement des malus |
| Commun | 40 % | 1 morceau gris du ❖ | 70 / 25 / 4 / 1 % |
| Rare | 18 % | 2 morceaux bleus | 35 / 50 / 12 / 3 % |
| Épique | 8 % | 3 morceaux violets | 15 / 35 / 40 / 10 % |
| Légendaire | 3,5 % | ❖ complet doré | 5 / 20 / 40 / 35 % |
| Originelle | 0,4 % | ❖ vide rouge | comme Légendaire (+ un effet originel : à venir) |
| Unique | 0,1 % | losange arc-en-ciel qui change de couleur | comme Légendaire (+ un effet unique : à venir) |

- **Nombre d'effets** : 1 → 30 %, 2 → 30 %, 3 → 20 %, 4 → 13 %, 5 → 7 %. Jamais deux fois le même.
- Chaque effet a **1 chance sur 4 d'être un malus** (Raté : que des malus). Malus léger 60 %, moyen 30 %, grave 10 %.
- Seulement des effets qui vont avec l'objet (tous les objets, armes, outils, armure).
- Les attributs **s'ajoutent** à ceux de l'objet. La durabilité ne descend jamais sous **un quart** de celle de l'objet.

### Effets déjà actifs

| Pour | Bonus | Malus |
|---|---|---|
| Tous | Durable +100 durabilité (commun), Robuste +250 (rare), Increvable +500 (épique), Inusable +1 000 (légendaire) | Fragile −100 (léger), Friable −250 (moyen), Maudit −500 (grave) |
| Armes | Aiguisé +1 dégât, Vif +5 % vitesse d'attaque, Lourd plus de recul (communs) ; Tranchant +2, Véloce +10 % (rares) ; Brutal +3 (épique) ; Massacreur +5 (légendaire) | Émoussé −1, Lent −5 %, Mou aucun recul (légers) ; Ébréché −2 (moyen) ; Brisé −3 (grave) |
| Outils | Rapide +10 % minage, Pratique +0,5 bloc de portée (communs) ; Très rapide +20 % (rare) ; Fulgurant +35 % (épique) ; Instantané +60 % (légendaire) | Poussif −15 %, Court −0,5 bloc (légers) ; Pesant −30 % (moyen) |
| Armure | Renforcé +1 armure, Ancré +5 % résistance au recul (communs) ; Blindé +2, Solide +1 robustesse (rares) ; Bastion +3, Agile +5 % vitesse (épiques) ; Vitalité +1 cœur, Forteresse +2 armure +2 robustesse (légendaires) | Fissuré −1 armure (léger) ; Lourd −5 % vitesse (moyen) ; Encombrant −10 %, Faible −1 cœur (graves) |

Les autres effets de la conception (B1 à B70, M1 à M34), les originels et les uniques viendront dans les
prochaines étapes. L'arc, l'arbalète, le bouclier, les élytres et la canne n'ont pour l'instant que les effets de durabilité.

### Les 7 secrets

Quand un tirage donne **Unique** sur un objet qui a un secret, il y a **1 chance sur 10** que ce soit son secret
(≈ 1 renforcement sur 10 000). **Un seul exemplaire de chaque secret par monde** (la liste est gardée dans les
données du monde) : s'il a déjà été forgé, c'est un Unique normal. Le pouvoir marche **dès l'obtention**.

Forger un secret : après les deux coups d'enclume, une demi-seconde de silence, puis un grondement grave (portail de
l'End, rugissement lointain, cloche grave) pendant qu'une spirale noire et violette monte autour de l'enclume, puis
elle éclate. Tout le monde voit « *Un secret a été forgé…* » dans le chat (sans dire lequel).

Dans l'infobulle, seul le **nom** du secret est écrit, en **texte corrompu** (la ligne n'est pas plus large que le nom) ;
ses lettres se dévoilent **une par une** avec l'usage, puis le nom et la description apparaissent **en vert**, la
description coupée en lignes d'environ 30 caractères (avec un petit message au joueur).

| Secret | Objet | Pouvoir | Nom complet au bout de |
|---|---|---|---|
| Immortel | plastron | les dégâts normaux touchent la vie comme d'habitude ; un coup qui devrait **tuer** est annulé et coûte **1 niveau d'XP** à la place (ex. niveau 103 → 102), la vie reste où elle était. Sans niveau, on meurt normalement. Petit son et particules à chaque sauvetage. Pas contre le vide ni `/kill` | 100 morts évitées |
| Désintégrateur | pioche | casse **instantanément** tout bloc cassable (pas la bedrock ni les blocs incassables), drops normaux | 5 000 blocs cassés |
| Aile d'ange | élytres | en vol plané, **maintenir « avancer »** (Z/W) pousse comme une fusée, sans fin et sans en consommer (traînée d'étincelles) ; **maintenir « reculer »** (S) freine doucement jusqu'à une vitesse de plané lente, sans arrêt brutal | 20 km planés |
| Couronne des ténèbres | casque | les monstres hostiles **ne ciblent plus** le joueur tant qu'il ne les a pas frappés (un monstre frappé redevient hostile envers lui). Les boss attaquent quand même : Ender Dragon, Wither, Warden, gardien ancien, Dévoreur. Les élites comptent comme des monstres normaux | 10 nuits dehors (1 nuit = 10 000 ticks dehors la nuit) |
| Élan | jambières | en sprint, **+15 % de vitesse par seconde** jusqu'à **+75 %** au bout de 5 s. À plein élan : on monte les **marches d'un bloc** sans sauter, les **sauts portent 50 % plus loin**, petite traînée de vent. Le sprint ne coûte **pas de faim** tant que l'élan est actif. Un coup reçu retire la **moitié** de l'élan ; arrêter de sprinter le remet à zéro | 20 km sprintés |
| Propulseur | bottes | en l'air, **maintenir « sauter »** fait monter comme un jetpack (petites flammes sous les pieds) : 3 s de vol, rechargé en touchant le sol. Le temps restant s'affiche en **barre rouge** à la place de la barre d'XP pendant le vol (tant que la réserve n'est pas pleine). Démarre après un court instant en l'air, pour que le saut normal, Bourrasque et Méga saut marchent comme avant ; pas de dégâts de chute pendant la poussée | 20 km parcourus en les portant |
| Collecteur d'âmes | épée | chaque monstre tué avec l'épée stocke **une âme** (max 10, affichées dans l'infobulle) ; chaque **clic droit** tire **une âme** en un **rayon droit** (24 blocs, arrêté par les blocs) qui traverse les créatures et fait **5 dégâts** à chacune. Tirs enchaînables (0,25 s entre deux) : 3 monstres tués = 3 tirs | 500 monstres tués |

## Marmite et soupes

Un **chaudron d'eau plein** devient une **marmite** dès qu'on y met un ingrédient (clic droit, 1 à 5 au choix). Avec une
source de chaleur juste en dessous (feu de camp allumé, feu, bloc de magma ou lave), la soupe cuit **30 s après le dernier
ingrédient**, puis se sert avec un bol (**3 bols** par marmite). Sans chaleur, rien ne cuit.
Un chaudron d'eau plein et chauffé **bout** (bulles, vapeur, bruit) : c'est le signe qu'il est prêt à recevoir les ingrédients.

- **Ingrédients** : tout ce qui se consomme (nourriture, potions, lait, miel…) plus le sucre, les œufs, le cacao, le blé,
  la citrouille, les champignons, la verrue du Nether, le varech, et le rayon de miel. Une fiole ou un bol est rendu.
- **Soupe libre** : la nourriture et la saturation des ingrédients s'additionnent (une viande crue compte comme cuite),
  avec **+10 % par ingrédient différent**, puis sont partagées en 3 bols (20 au plus par bol).
- **Mauvais ingrédients** (chair putréfiée, œil d'araignée, pomme de terre empoisonnée, poisson-globe) : un seul suffit
  pour que chaque bol soit un **ragoût suspect** avec un effet négatif au hasard (poison, faiblesse, cécité, nausée,
  faim ou wither).

| Soupe | Nourriture par bol |
|---|---|
| Bouillon clair | 1 à 4 |
| Soupe | 5 à 8 |
| Soupe épaisse | 9 à 12 |
| Potée copieuse | 13 et plus |

### Recettes secrètes

Les 5 ingrédients exacts, dans n'importe quel ordre. La soupe nourrit comme une soupe libre et donne ses effets.

| Soupe | Ingrédients | Effets |
|---|---|---|
| Soupe de mami | carotte, 2 pommes de terre, 2 bœufs crus | Régénération I (30 s) |
| Soupe de viande | bœuf, porc, mouton, 2 poulets (crus) | Force I (3 min) |
| Soupe de poisson | carotte, pomme de terre, betterave, 2 morues crues | Respiration aquatique (5 min), Grâce du dauphin (1 min) |
| Soupe sucrée | sucre, œuf, pomme, baies sucrées, baies lumineuses | Rapidité I (3 min) |
| Soupe dorée | carotte dorée, pomme dorée, fiole de miel, tranche de pastèque scintillante, œuf bleu | Régénération II (10 s), Absorption II (2 min) |
| Soupe terremerair | poulet, saumon, bœuf (crus), pomme de terre, carotte | Rapidité I, Grâce du dauphin, Chute lente (2 min) |

## Lances, pépites et flèches

### Lances en rubis et en astérite

Elles marchent comme les lances de la 1.21.11 (coup d'estoc, charge en courant) et acceptent les mêmes
enchantements (Fente, Lancée…).

| | Diamant | **Rubis** | **Astérite** | Netherite |
|---|---|---|---|---|
| Fabrication | 1 diamant + 2 bâtons | **1 rubis + 2 bâtons** | **lance en diamant + modèle + 1 lingot (table de forge)** | lance en diamant + modèle + 1 lingot |
| Dégâts de base | 3 | **3,5** | **5** | 4 |
| Durée d'un coup (s) | 1,05 | **0,95** (la plus rapide) | **1,1** | 1,15 |
| Multiplicateur de la charge | ×1,075 | **×1,1** | **×1,15** | ×1,2 |
| Durabilité | 1561 | **1800** | **2500** | 2031 |

### Pépites

**Pépites de diamant, de rubis, de netherite et d'astérite** : 1 gemme ou 1 lingot = 9 pépites. On peut refaire un
lingot de netherite ou d'astérite avec 9 pépites, mais **pas un diamant ni un rubis** (on ne recolle pas des éclats
de gemme). Le cuivre, le fer et l'or ont déjà les leurs.

### Flèches en matériaux

- **1 pépite → 2 pointes de flèche** de ce matériau.
- **Pointe + bâton + plume** (en colonne, comme le silex) → **2 flèches**.
- Elles se tirent à l'arc, à l'arbalète et au distributeur. Infinité ne marche pas avec elles (seulement avec les
  flèches normales).

| Flèche | Dégâts de base (normale : 2) | Effet |
|---|---|---|
| Cuivre | 3 | Pendant un orage, **50 %** de chance que la foudre tombe sur la cible (à ciel ouvert) |
| Fer | 3 | **Passe à travers les boucliers** |
| Or | 2 | Les créatures tuées lâchent **deux fois plus d'expérience** |
| Diamant | 2 | **Ignore la moitié de l'armure** de la cible |
| Rubis | 4 | Beaucoup plus de dégâts, mais **se brise toujours** à l'impact (rien à ramasser) |
| Netherite | 2 | Ne brûle pas ; **met le feu** à la cible (5 s). Traînée de flammes en vol |
| Astérite | 2 | Ne brûle pas ; **assomme** la cible 1,5 s (0,75 s pour un boss), comme Parade. Traînée d'étoile en vol |

## Événements aléatoires

À chaque **tombée de la nuit** (à partir du 3e jour), chaque joueur a une chance de subir un événement :
**25 %** commun, **8 %** rare (menace 20+), **3 %** très rare (menace 50+). L'éclipse se tire à **midi**.
Chaque événement a sa boss bar (progression) et un son au début ; rien n'est écrit dans le chat, c'est à toi
de repérer d'où vient la menace. Il donne une **récompense**
(butin d'élite d'un rang au-dessus de la menace, plus ou moins généreux selon la rareté).

### Communs

| Événement | Ce qui se passe | Comment gagner |
|---|---|---|
| **Horde de zombies** | 10 à 40 zombies selon la menace, depuis une direction. Composition qui évolue (zombies du désert, villageois, bébés, casseurs de portes). 1 à 6 élites, et le **chef a toujours un rang au-dessus** | Tuer le chef : la horde fuit |
| **Régiment de squelettes** | 6 à 16 squelettes **en formation** (vagabonds et embourbés quand la menace monte) + un **porte-étendard** élite qui leur donne Résistance et Vitesse | Tous les tuer (le porte-étendard d'abord !). Bonus : flèches à effet + arc enchanté |
| **Infestation** | 2 à 4 **nids** (pierre infestée dans des toiles) crachent poissons d'argent, araignées, araignées venimeuses, endermites. La roche autour se truffe de blocs infestés | Détruire tous les nids |

### Rares

| Événement | Ce qui se passe | Comment gagner |
|---|---|---|
| **Siège** | Seulement si tu es près de ton lit. 3 vagues encerclent ta base : zombies casseurs de portes → squelettes et creepers → mélange + vindicateurs + chef élite | Tenir les 3 vagues |
| **Festin** | Des élites ont trouvé un filon près de toi et le dévorent. S'ils le finissent, ils évoluent | Les tuer avant : le reste du filon est à toi |
| **Brèche du Nether** | Seulement si tu es déjà allé dans le Nether. Un portail s'ouvre et crache des mobs du Nether (blazes, wither squelettes, brutes selon la menace) | Casser son cadre d'obsidienne. Bonus : bâtons de blaze + or |

### Très rares

| Événement | Ce qui se passe |
|---|---|
| **Lune de sang** | Toute une nuit : spores rouges, monstres en plus, **élites ×2**, **évolution ×2**. Récompense pour ceux qui survivent jusqu'à l'aube sans mourir |
| **Revanche** | Un ennemi juré qui t'a tué vient te chercher, avec une escorte de son espèce |
| **Éclipse** | En plein jour, la nuit tombe d'un coup pendant 5 minutes : **chaque monstre qui apparaît est un élite** |

### Les cloches de défi (lancées par le joueur)

Il y a **3 cloches de défi**, une par monde. Chacune ne sonne **que dans son monde** : clic droit, et le défi
commence à l'endroit où elle a sonné. Ce ne sont pas des boss : ce sont des événements à difficulté **fixe**
(elle ne dépend pas de la menace), de plus en plus durs d'un monde à l'autre (**Overworld < Nether < End**), qui
rapportent de l'**équipement**. Chaque cloche est à **usage unique** : à la fin du défi, elle éclate.

| Cloche | Texture | Où la trouver (10 % par coffre) |
|---|---|---|
| **Overworld** | cuivre à cerclage oxydé, runes cyan | donjons, puits de mine abandonnés, avant-postes de pillards |
| **Nether** | pierre noire cerclée d'or, runes de lave | forteresses, bastions |
| **End** | obsidienne violette cerclée de pourpre, runes violettes | cités de l'End |

**Overworld** (milieu de partie)

| Vague | Monstres | Butin si on la tient |
|---|---|---|
| 1 | 4 zombies, 4 squelettes | pièce en fer enchantée (niveau 8 à 12) |
| 2 | 5 zombies, 4 squelettes, 3 araignées ; 1 élite Fer | pièce en fer bien enchantée (20 à 30), ou arc (30 %) |
| 3 | 5 zombies, 4 squelettes, 6 poissons d'argent ; élites Or et Fer | pièce en diamant enchantée (10 à 15) |
| 4 | 5 zombies, 4 squelettes, 4 zombies du désert, 5 araignées sauteuses ; élites Or, Fer, Fer | pièce en diamant bien enchantée (25 à 30), ou livre de la table en rubis (30 %) |
| 5 | 6 zombies, 5 squelettes, 4 vagabonds, 5 araignées ; **chef élite Diamant** et 2 élites Or | pièce **en rubis** enchantée (30) |

**Nether**

| Vague | Monstres | Butin si on la tient |
|---|---|---|
| 1 | 4 squelettes wither, 3 cubes de magma, 3 blazes ; 1 élite Fer | pièce en diamant enchantée (10 à 15) |
| 2 | 4 squelettes wither, 3 brutes piglins, 3 blazes, 2 cubes de magma ; élites Or et Fer | pièce en diamant bien enchantée (25 à 30), ou arc (30 %) |
| 3 | 4 squelettes wither, 3 brutes, 3 hoglins, 3 blazes, 2 cubes de magma ; 2 élites Or | pièce en rubis enchantée (20 à 25) |
| 4 | 5 squelettes wither, 4 brutes, 3 hoglins, 4 blazes, 2 cubes de magma ; élites Diamant, Or, Or | pièce en rubis bien enchantée (30), ou livre de la table en rubis (30 %) |
| 5 | 6 squelettes wither, 5 brutes, 3 hoglins, 4 blazes, 2 cubes de magma ; **chef élite Netherite** et 2 élites Diamant | pièce **en netherite** enchantée (30) |

**End** (fin de partie)

| Vague | Monstres | Butin si on la tient |
|---|---|---|
| 1 | 5 endermen, 5 endermites ; 1 élite Or | pièce en rubis enchantée (20 à 25) |
| 2 | 6 endermen, 2 shulkers, 4 endermites ; 2 élites Or | pièce en rubis bien enchantée (30), ou livre de la table en rubis (30 %) |
| 3 | 7 endermen, 4 shulkers, 4 endermites ; élites Diamant et Or | pièce en netherite enchantée (20 à 25) |
| 4 | 8 endermen, 5 shulkers, 5 endermites ; élites Diamant, Diamant, Or | pièce en netherite bien enchantée (30), ou livre de la table en rubis (30 %) |
| 5 | 10 endermen, 5 shulkers, 5 endermites ; **chef élite Netherite avec Résistance** et 2 élites Diamant | pièce **en astérite** enchantée (30) |

Règles communes :

- Les monstres arrivent **de tous les côtés**, entre 14 et 22 blocs de la cloche.
- **La cloche quitte ta main** et flotte au centre de la zone, en tournant sur elle-même. À la
  fin du défi (victoire, départ avec le butin, fuite, mort ou partie quittée), elle **éclate comme un œil de
  l'Ender** et ne revient jamais. Si le défi ne peut pas démarrer (Paisible, mauvais monde, autre événement en
  cours), elle reste dans ta main.
- **La zone** est un cercle de particules de **32 blocs** de rayon (flammes cyan pour l'Overworld, rouges pour le
  Nether, violettes pour l'End). Dehors : **Assombrissement** et **compte à rebours de 10 s** ; revenir l'annule.
  À 0, le défi est perdu.
- **20 s de pause** entre deux vagues. Pendant la pause, **clic droit sur la cloche posée au centre** : on s'arrête
  et on part avec le butin gagné. Pendant une vague, impossible de s'arrêter.
- **Le butin** = l'équipement des vagues **et tout ce que lâchent les monstres** (rien ne tombe au sol ; l'XP reste
  normale). Il est donné à l'arrêt ou après la 5e vague (aux pieds du joueur si l'inventaire est plein).
- **Défi perdu** (mort, compte à rebours écoulé, changement de monde ou partie quittée) : les monstres disparaissent
  et tout le butin est perdu. Un monstre de défi ne devient jamais un ennemi juré : l'inventaire du joueur mort
  tombe au sol normalement.
- Un monstre **bloqué** 3 s casse le bloc qui le gêne (blocs tendres seulement : terre, bois, pierre, pierre
  des abîmes, pierre de l'End ; jamais l'obsidienne ni un coffre) ou, si tu es au-dessus de lui, **monte sur un
  pilier** de pierre (les piliers disparaissent à la fin).
- Commandes : `/elite evenement defi`, `defi_nether`, `defi_end` (sans cloche, et dans n'importe quel monde).

## Boss : le Dévoreur des Profondeurs

Quelque part, très loin sous la couche 0, quelque chose dort enroulé au milieu d'une caverne tapissée de
minerais. Ce n'est **plus un événement aléatoire** : c'est un boss qui vit dans son **nid**, et qu'on peut
aller chercher dès le début de la partie (aucune condition à remplir).

<details>
<summary>Spoiler : le nid et le combat</summary>

- **Le nid** : une grande arène souterraine (environ **35 blocs de large et 13 de haut**, sol plat et dégagé
  d'environ 32 blocs pour se battre, bords irréguliers), **uniquement
  sous la couche 0** dans l'Overworld, dans tous les biomes. Très rare : environ **un nid tous les 1 000 blocs**
  (une case de 64 × 64 tronçons, soit 1 024 blocs de côté, contient un nid). C'est une **vraie structure** :
  `/locate structure mcextended:nid_devoreur` donne le plus proche. Seules les zones encore jamais explorées
  peuvent en recevoir un.
- **Les parois** sont couvertes de minerais (version ardoise des abîmes) en **génération ×2** : charbon, fer,
  cuivre, redstone, or et lapis sont **deux fois plus fréquents** que dans une grotte normale ; diamant,
  émeraude et rubis y sont aussi, mais en quantité normale. Le nid et ses minerais restent après le combat.
- **Le Dévoreur** y dort **enroulé sur lui-même**, immobile. Un seul par nid : une fois tué, il ne revient pas.
- **Réveil** : quand un joueur (hors créatif/spectateur) s'approche à **moins de 15 blocs**, mine un **minerai
  du nid**, ou le frappe. Il rugit, sa **barre de boss rouge** apparaît (visible jusqu'à 48 blocs) ; une seule barre par Dévoreur,
  retirée quand tu t'éloignes, meurs, te déconnectes ou changes de dimension.
- **Apparence** : un mille-pattes cuirassé géant (environ 7 blocs de long) **rouge rubis** : plaques de rubis
  semées d'éclats de minerais, pattes qui avancent en vague, grosses pinces, antennes, **yeux ambre** qui
  brillent dans le noir. Ses **8 segments suivent le chemin de sa tête** : son corps se courbe dans les virages.
- **On peut le toucher sur tout le corps** : la tête a sa boîte (2 × 1,5 blocs) et chaque segment a la sienne
  (1,6 × 1,5 blocs) ; un coup (ou une flèche) sur la queue blesse le Dévoreur comme un coup sur la tête.
- **Déplacements** : il tourne en douceur (pas de demi-tour sur place), ralentit dans les virages, et entre
  deux attaques il **tourne autour de toi** à environ 9 blocs en changeant parfois de sens.
- **Statistiques** : 600 PV, armure 12, morsure 14, insensible au feu et au recul, ne disparaît jamais.
- **Entre deux attaques**, il fait une courte pause, puis choisit au hasard (jamais deux fois la même d'affilée) :
  - **Charge** : il fonce sur toi, te **mord** (**Poison II pendant 8 s**), puis **s'éloigne** quelques secondes ;
  - **Enfouissement** : il **s'enfonce dans le sol en 1 s** (débris, bruits de roche), puis est invisible et
    intouchable. Quelques secondes
    plus tard, **le sol tremble** (particules, grattements) **là où tu étais** dans un rayon de 3 blocs :
    environ 1,75 s après, il **surgit** à cet endroit et **sort du sol en montant** (0,75 s). Resté dans la
    zone : **20 dégâts** et tu es projeté en l'air. Sorti à temps : rien ;
  - **Ponte** : il pond **toujours 3 œufs** (à 3 places différentes) qui se cassent en **un coup** ; s'ils ne sont pas cassés, ils **éclosent en
    7 s** et libèrent chacun un **bébé Dévoreur** (petit mille-pattes, 10 PV, rapide, il fonce sur toi ;
    jamais élite). Pendant la **dernière seconde**, l'œuf **craque** (bruit de coquille, spores rouges) : dernier
    moment pour le casser. **Au plus 2 pontes** : ensuite il ne pond plus tant que **tous** les bébés et œufs
    qu'il a créés ne sont pas morts ou cassés ; il choisit alors une autre attaque. Quand il n'en reste plus,
    il peut de nouveau pondre (2 fois au plus, et ainsi de suite).
- **Régénération** : s'il est blessé, il va parfois **manger un minerai** du nid (le bloc disparaît) pour se
  soigner de **5 %** de sa vie (8 % en rage), **au plus un minerai toutes les 20 s**, et jamais sous terre.
  Il ne mange que les minerais qu'il peut atteindre (au sol ou en bas des parois). Mine-les avant lui !
- **Rage (sous 30 %)** : plus rapide, pauses et enfouissements plus courts, surgissement plus fort (26 dégâts).
- **Récompenses** (toujours lâchées à sa mort) :
  - la **Mandibule du Dévoreur** : une de ses pinces, rouge rubis (ingrédient rare, pas encore d'usage) ;
  - un **livre de Voracité** (voir plus bas) ;
  - la **Tête du Dévoreur**, un trophée ;
  - une poignée de **minerais divers** : fer, or et cuivre bruts, diamants, émeraudes, rubis, lapis, redstone ;
  - **1 500 points d'XP**.

La **Mâchoire du Dévoreur** (pioche) et le **Cœur du Dévoreur** (+2 cœurs de vie) ne sont plus lâchés ;
ceux déjà obtenus fonctionnent toujours et le bonus de vie déjà gagné reste.
</details>

### Voracité

Enchantement de **pioche**, niveau unique, qu'on ne trouve **que sur le livre lâché par le Dévoreur** (ni table,
ni butin, ni villageois). Chaque bloc de **roche** miné (pierre, ardoise des abîmes, tuf, granite, diorite,
andésite) a **1 chance sur 4** de donner **1 point d'XP**.

### Tête du Dévoreur

Bloc décoratif : se pose **au sol** (tournée vers toi) ou **sur un mur** (comme une tête de dragon).
Alimentée en **redstone**, elle fait **claquer ses pinces**.

## Boss : le Chevalier déchu

Un **chevalier fantôme** (corps de joueur ×1,2, translucide et bleuté, toujours lumineux) qui attend
**à genoux** au centre d'un **arc en ruine**. Duel à l'épée, sans aucun texte ni dialogue.

### Les arcs en ruine

- Structure de surface `mcextended:arc_en_ruine` (trouvable avec `/locate structure mcextended:arc_en_ruine`),
  dans les plaines, prairies, forêts, collines venteuses, savanes et taïgas. Rareté d'un **temple du désert**
  (une case de 32 × 32 tronçons, 8 au minimum entre deux arcs).
- 4 variantes, tournées au hasard : l'**arc entier** (1 fois sur 4) et **3 arcs détruits**. L'arc est **posé sur le
  terrain** (hauteur médiane de son emprise) : le socle et ses marches dépassent du sol, l'arène (23 × 19 blocs,
  4 piliers, lanternes suspendues) est surélevée de 3 blocs. Le terrain est raboté en douceur autour, comblé sous le
  socle s'il descend, et seul l'intérieur de l'arène est dégagé (aucun trou creusé autour). Pas d'arc sur un terrain
  trop accidenté (plus de 6 blocs d'écart sur son emprise).
- **Un seul chevalier par monde** : le premier arc entier qu'un joueur approche (environ 16 à 32 blocs) le reçoit. Le
  monde s'en souvient. Tous les autres arcs (détruits, ou entiers après le premier) ont à la place une
  **épée en rubis bien enchantée** plantée dans l'enclume (niveau 30, au moins Tranchant IV et Solidité III) :
  un clic (droit ou gauche) la ramasse.

### Le combat

- **400 PV**, **10 d'armure**, recul presque nul. À genoux, il est **intouchable**.
- Le combat commence quand un joueur (survie ou aventure) **entre dans l'arène** : il se relève (1,5 s), sa
  **barre de boss bleue** s'affiche (40 blocs) et **sa musique** remplace celle du jeu.
- **Mur spectral** : tant que le combat dure, un joueur de l'arène ne peut **ni en sortir** (même avec une perle
  de l'Ender) **ni monter à plus de 5 blocs** au-dessus du sol : il est renvoyé dedans. On ne peut **pas poser de
  blocs** dans l'arène (pas de pilier pour tricher). Le mur se voit (points de lumière bleue).
- **Combos**, chacun annoncé par un **geste lisible** (pose, lame qui s'illumine de flammes d'âme, son), puis le coup :

| Combo | Annonce | Coups |
|---|---|---|
| Coup lourd | lame levée à deux mains, 1 s, son de charge du Warden | 14 dégâts, large devant lui |
| Taille | épée armée sur le côté, 0,65 s | 8 puis 9 (puis 10 en phase 2 et 3), un petit pas à chaque coup |
| Ruée (de loin : à plus de 7 blocs, 5,5 en phase 2 et 3) | penché en avant, lame pointée, 0,8 s | fonce ~10 blocs, 11 dégâts au contact |

- Tous ses coups se **parent au bouclier**. **Parade** fonctionne : une parade réussie l'étourdit (moitié moins
  longtemps, comme tous les boss) et **casse le combo en cours**. **Chargement** s'applique normalement.
- Après chaque combo, un temps de **récupération** (0,8 s, 0,5 s enragé) : c'est le moment de frapper. Puis une
  courte pause (environ 1 s, presque rien enragé) pendant laquelle il te **poursuit** (plus vite qu'avant).
- **Sa garde** : entre deux combos, il **pare parfois un coup venu de face** (30 % en phase 1, 25 % en phase 2,
  15 % enragé ; au plus une fois toutes les 3,5 s). On le voit : épée en travers devant lui, étincelles, bruit de
  bouclier. Pendant 0,6 s il pare tout ce qui vient de face (inutile de marteler), puis il **riposte** aussitôt.
  Il ne pare **jamais pendant ses combos** ni étourdi par Parade ; les coups **dans le dos** et le **Chargement au
  maximum** passent toujours. Il pare aussi les flèches tirées de face.
- **Si tous les joueurs de l'arène meurent ou partent**, il retourne à genoux avec **toute sa vie** (l'arène reste abîmée).
  Il ne devient **jamais élite ni ennemi juré** (même s'il te tue) et il n'y a **qu'un chevalier par arène**.

### Les 3 phases

Chaque changement de phase : il lève son épée vers le ciel (2 s, intouchable), puis l'arène change.

1. **100 % → 66 %** : coup lourd et double taille.
2. **66 % → 34 %** : **le sol s'effondre** par endroits (5 cratères de 1 à 2 blocs, loin du centre). Triple taille
   et ruée. **À mi-vie**, **3 épées spectrales** tournent autour de lui ; toutes les 3 à 5 s, l'une d'elles se
   place au-dessus de lui, **rougeoie** (0,9 s) puis file vers toi : **5 dégâts** (bloquables au bouclier).
3. **Sous 34 %** : **les lanternes s'éteignent** et l'obscurité tombe sur les joueurs de l'arène. Son **aura se
   fissure** (fêlures lumineuses) : **enragé**, **+40 % de vitesse**, gestes plus rapides (×0,8), épées plus
   fréquentes, mais il prend **+50 % de dégâts**.

### Butin

- Le **livre légendaire « L'âme spectrale »** (nom violet) et **1 000 points d'XP**.

### L'âme spectrale

Enchantement d'**épée**, niveau unique, qu'on ne trouve **que sur le livre du Chevalier déchu** (ni table, ni
butin, ni villageois). Une **lame spectrale flotte** au-dessus de ton épaule tant que l'épée est en main. Chaque
coup d'épée qui touche est suivi, **0,3 s plus tard**, d'un **second coup** : la lame file frapper la même
cible pour **50 % des dégâts** du premier coup (avant armure). Pas de recharge.

## Boss : le Calamar géant de l'End

### Son île

Une petite île flottante dessinée par l'auteur, avec une **plateforme ronde de 21 blocs de diamètre** posée sur des
piliers (sol à la hauteur 64). Elle apparaît dans les **îles extérieures de l'End** (hautes terres, terres moyennes,
terres stériles, petites îles), toujours au-dessus du vide, environ une tous les 500 blocs. **Un calamar par
île** : il se cache dessous et apparaît la première fois qu'on approche de l'île. Une fois vaincu, il ne revient pas.

### Le combat

On ne voit **jamais son corps** : il se cache dans l'île, 12 blocs sous la plateforme, et seuls ses **tentacules**
(13 blocs de long) sortent du vide juste au-delà du bord. Il dort tant que personne ne pose le pied sur la plateforme.

- **500 PV**, barre de boss violette. On le blesse en frappant ses **tentacules** (épée, flèches…).
- **4 tentacules** autour de l'île. Après chaque attaque, le tentacule replonge et ressort ailleurs.
- **Pas de blocs posés** pendant le combat (ni pont ni pilier). Si personne n'est plus sur l'île (ou tout le monde
  est mort) pendant 5 s, il replonge et retrouve toute sa vie.

### Les attaques

Chaque attaque est annoncée : le tentacule **brille en blanc** pendant son élan.

| Attaque | Ce qu'il fait | Comment l'éviter |
|---|---|---|
| **Fouet** | Il se cambre en arrière (1,6 s), puis s'écrase en ligne droite sur l'île vers toi : **12 dégâts**. Il reste ensuite **couché sur l'île 2 s** : c'est le moment de le frapper. | Particules violettes au sol sur la ligne visée : sors de la ligne. |
| **Balayage** | Il se couche au ras de l'île (1,4 s), puis la traverse d'un côté à l'autre (130°) : **9 dégâts** et projeté sur le côté. | **Saute** par-dessus. |
| **Agrippe** | Il se tend vers toi (1,2 s) puis t'attrape : **8 dégâts**, et il te **traîne vers le bord** (2 blocs par seconde). Arrivé au bord, il **replonge en t'emportant dans le vide** (18 blocs sous l'île, puis il te lâche). Un pilier ou un bloc sur le chemin le fait lâcher. | Des particules marquent l'endroit visé un peu avant : écarte-toi. Attrapé : **3 coups** sur le tentacule te libèrent, même pendant le plongeon. |

**Sous la moitié de sa vie** : 2 tentacules de plus sortent du vide (6 en tout), **deux attaques partent en même
temps** et les élans sont **30 % plus courts**. **L'île se fissure** : 4 crevasses partent du centre et s'ouvrent
jusqu'au vide en 4 secondes, sur toute l'épaisseur de l'île. Si le calamar se rendort (tout le monde parti ou mort),
l'île se referme ; une fois le calamar vaincu, les crevasses restent.

Ses tentacules sont **immenses** : leur tronc descend environ 45 blocs sous l'île, on les voit sortir du vide.
Le calamar n'est ni élite ni ennemi juré, même s'il te tue.

### Sa mort

Ses tentacules **se tordent de douleur** en hurlant et en rougissant pendant 2 secondes, puis **s'effondrent** et
glissent dans le vide.

### Butin

Tout tombe aux pieds du joueur qui l'a vaincu (ou au centre de l'île) :

- **2 000 points d'XP** ;
- le **livre légendaire « Nuage d'encre »** (nom violet) ;
- le trophée **Tentacule du Calamar** ;
- **8 Essences du Vide** : objet exclusif, qu'on ne trouve que sur le calamar. Elles serviront à
  fabriquer la future pierre de passage (waystone) ; pas encore d'usage ;
- **6 à 10 carapaces de shulker**, **8 à 16 perles de l'Ender**, **3 à 6 fioles de souffle du dragon**.

### Nuage d'encre

Enchantement de **plastron**, niveau unique, qu'on ne trouve **que sur le livre du Calamar géant** (ni table, ni
butin, ni villageois). Quand un coup te laisse à **4 cœurs ou moins**, tu lâches un **nuage d'encre noire** : les
monstres à **10 blocs** autour sont **aveuglés** et **te perdent de vue pendant 4 s**, le temps de fuir ou de boire
une potion. **Recharge de 2 minutes**, affichée sur le plastron. Les boss (150 PV ou plus : Wither, Warden,
Dragon, boss du mod) n'y sont pas sensibles.

### Tentacule du Calamar

Trophée qui se pose au sol (ses ventouses regardent vers toi) : un petit tentacule qui **ondule doucement**.
Alimenté par la **redstone**, il **s'agite** dans tous les sens avec des bruits de succion.

## Commandes (triche activée)

- `/elite summon <mob> <rang> [trait]` : fait apparaître un élite. Ex. : `/elite summon minecraft:zombie netherite explosif`
- `/elite evoluer` : fait évoluer l'élite le plus proche (16 blocs).
- `/elite menace` : affiche la menace là où tu es et les chances de chaque rang.
- `/elite evenement <nom>` : lance un événement sur toi (`horde`, `regiment`, `infestation`, `siege`, `festin`, `breche`, `lune_de_sang`, `revanche`, `eclipse`, `meteorites`, `defi`, `defi_nether`, `defi_end`). Les conditions de lit, de Nether et d'heure sont ignorées. Lancée ainsi, la pluie de météorites fait tomber une météorite (jamais vide) 10 secondes après le début.
- `/elite evenement stop` : arrête l'événement en cours.
- `/renforcement grade <rate|commun|rare|epique|legendaire|originelle|unique>` : renforce l'objet tenu en main avec ce grade (tirage complet des effets, avec les sons). Gratuit.
- `/renforcement effet <id> [<id>…]` : pose exactement ces effets (auto-complétion des identifiants : `massacreur`, `veloce`, `durable`, `mou`…), en gardant le grade de l'objet (Commun s'il n'en avait pas). Ex. : `/renforcement effet massacreur veloce emousse`
- `/renforcement retirer` : enlève le renforcement ; `/renforcement info` : affiche le grade et les effets.
- `/renforcement secret <immortel|desintegrateur|aile_ange|couronne|elan|propulseur|collecteur>` : pose ce secret
  (grade Unique, tirage des effets) sur l'objet tenu en main s'il est du bon type, avec la séquence spéciale. Ne compte
  pas dans la limite « une fois par monde ».
- `/renforcement reveler` : révèle d'un coup le nom du secret de l'objet tenu en main.
- `/elite devoreur nid` : creuse un nid du Dévoreur **16 blocs sous tes pieds**, avec le Dévoreur endormi dedans (la commande donne ses coordonnées). `/summon mcextended:devoreur` donne un Dévoreur déjà réveillé.
- `/elite calamar ile` : pose l'**île du calamar** sous tes pieds (le centre de la plateforme sous toi ; tu es placé à côté du pilier central), avec le **Calamar géant de l'End** caché dessous ; il se réveille aussitôt. Ne compte pas dans « un seul par monde ».
- `/elite chevalier arc` : pose l'**arc entier** centré sur toi (posé sur le bloc où tu te tiens ; tu es ensuite placé devant l'entrée nord) avec le **Chevalier déchu** à genoux. `/elite chevalier arc_detruit` : un arc détruit avec son épée en rubis plantée. `/elite chevalier invoquer` : le chevalier seul, avec une arène de 23 × 19 blocs autour de lui (comme `/summon mcextended:chevalier_dechu`).

## Équilibrage

Tous les chiffres sont regroupés dans :
- `src/main/java/com/mcextended/elite/EliteRank.java` : stats des rangs ;
- `src/main/java/com/mcextended/elite/EliteThreat.java` : calcul de la menace et chances d'élites ;
- `src/main/java/com/mcextended/elite/EliteRewards.java` : butin ;
- `src/main/java/com/mcextended/event/EventManager.java` : chances des événements (`COMMON_CHANCE`, `RARE_CHANCE`…) ;
- `src/main/java/com/mcextended/ruby/RubyContent.java` : stats des outils et de l'armure en rubis ;
- `src/main/java/com/mcextended/meteor/MeteorContent.java` : stats de l'astérite et chance du modèle dans l'End ; `MeteorFall.java` : explosion, taille de la boule, minerais, chance d'être vide, distance de chute ; `event/MeteorShowerEvent.java` : chance de pluie et de météorite ;
- `src/main/java/com/mcextended/arrow/ArrowMaterial.java` : dégâts de base des flèches ; `MaterialArrow.java` : chance de foudre, durée de l'étourdissement, part d'armure ignorée, durée du feu ; `meteor/StarLantern.java` : rayon de la lanterne d'étoile ;
- `src/main/java/com/mcextended/capture/SoulOrb.java` : nombre d'utilisations de l'orbe d'âme ;
- `src/main/resources/data/mcextended/worldgen/placed_feature/ruby_ore.json` : fréquence du rubis (`"chance": 2` = un essai un chunk sur deux ; mets `1` pour en avoir deux fois plus) ;
- `src/main/java/com/mcextended/boss/DevourerEntity.java` : combat du Dévoreur (portées, dégâts, durées) ; `DevourerNestPiece.java` : forme et minerais du nid ; `DevourerNestStructure.java` : profondeur du nid (centre entre les couches -48 et -14) ; `DevourerRewards.java` : ses récompenses ;
- `src/main/resources/data/mcextended/worldgen/structure_set/nid_devoreur.json` : rareté des nids (`"spacing": 64` = un nid par case de 64 × 64 tronçons ; `"separation": 24` = écart minimum entre deux nids, en tronçons).

Textures :
- la **gemme** (rubis taille carrée) et le **bloc** sont dessinés pour le mod ; leurs sources sont dans
  `art/textures/` (grilles de caractères `.sprite.txt`, un caractère = un pixel), à rendre en PNG avec le
  skill `minecraft-textures` (voir plus bas) ;
- le **minerai** est la deepslate de Minecraft avec des éclats de rubis (fragments du minerai de diamant
  recolorés et réarrangés), pour se fondre dans les mines comme les minerais vanilla ;
- les **outils** et l'**armure** reprennent les textures du diamant de Minecraft, recolorées en rouge rubis ;
- l'**astérite** est un **alliage** gris anthracite à reflets bleu-violet (formes du diamant, du lingot de fer et des
  débris de netherite repeintes avec une rampe de métal), avec des lignes croisées gravées comme dans le fer
  météorique et quelques points brillants comme des étoiles ; les outils ont un **manche en métal clair** ; le
  lingot et les fragments sont un peu plus bleutés pour ne pas ressembler à la netherite. Script : `art/textures/asterite_alloy.py`.
  Le **minerai** est la roche météorique avec des éclats de métal incrustés ; son **dessus** montre un gros éclat scié
  à plat avec le quadrillage du fer météorique (script : `art/textures/asterite_ore.py`).
  La roche météorique et la roche brûlante (animée) viennent de la roche noire et du magma.
- la **lance en rubis** reprend la lance en diamant recolorée ; la **lance en astérite**, les **pépites d'astérite** et
  la **lanterne d'étoile** (cadre en astérite, flamme blanc bleuté) passent par le même script d'alliage ;
  les **pépites** sont dessinées pour le mod (`art/textures/item/*_nugget.sprite.txt`) : éclats tranchants d'une gemme
  brisée pour le diamant et le rubis, pépites à contour net (comme le fer et l'or) pour la netherite et l'astérite ;
- les **pointes de flèche** sont dessinées par `art/textures/arrows.py` (seulement la pointe en matériau, arête claire) ;
  les **flèches** (objet et en vol) sont celles de Minecraft avec la pointe repeinte dans le matériau. En vol, la flèche
  en netherite laisse des flammes et de la fumée, celle en astérite de la poussière d'étoile bleu-violet.

## Compiler et tester

Il faut un JDK 21.

- `gradlew build` : crée le mod dans `build/libs/minecraft-extended-0.14.0.jar` ;
- `gradlew runClient` : lance un Minecraft de test avec le mod ;
- `gradlew runClientGameTest` : test automatique (crée un monde, fait apparaître des élites, vérifie tout, prend des captures dans `build/run/clientGameTest/screenshots`).

Pour jouer : copie le `.jar` dans `%APPDATA%\.minecraft\mods` (avec Fabric Loader et Fabric API pour la 1.21.11).

## Développer avec Claude

Le projet contient deux skills Claude Code (dans `.claude/skills/`), utilisés automatiquement par Claude
quand il travaille sur le mod :
- **minecraft-textures** : dessiner des textures pixel art originales (grilles de caractères → PNG,
  planche d'aperçu, générateur d'armure portée, guide de style) ;
- **minecraft-game-design** : proposer et trier des idées de gameplay et d'histoire selon les goûts de
  l'auteur, en s'appuyant sur le journal [`docs/design/decisions.md`](docs/design/decisions.md)
  (idées gardées, refusées et pourquoi).

---

*Minecraft Extended n'est pas un produit officiel Minecraft. Il n'est ni approuvé par Mojang ou Microsoft, ni associé à eux.*
