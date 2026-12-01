# Journal des décisions de design — Minecraft Extended

Ce fichier garde la trace des idées **gardées** et **refusées**, avec la raison donnée par l'auteur.
À lire avant de proposer une nouvelle idée ; à compléter après chaque décision.

## Ce que l'auteur cherche

- **Allonger la durée de vie** du jeu : de vrais objectifs en late game et en end game.
- **De vrais défis** : certains ennemis doivent être *craints*, pas juste plus de points de vie.
- **Des secrets cachés, très durs, très bien récompensés** : il adore les jeux qui cachent quelque chose de
  surprenant et d'extrêmement difficile.
- **De l'originalité** : si d'autres mods font déjà pareil, ce n'est pas intéressant tel quel.
- **Du gameplay, pas des gadgets** : les fioritures cosmétiques sans effet de jeu sont retirées.

## Gardé

| Version | Idée | Notes de l'auteur |
|---|---|---|
| 0.1 | Mobs élites à rangs Charbon → Netherite, difficulté qui monte avec le temps | « certains de ces mobs DOIVENT être craints » |
| 0.2 | Évolution : les élites mangent les minerais et montent en rang | choisie parmi 3 pistes (« l'idée 2 me plaît ») |
| 0.2 | Ennemis jurés : le monstre qui te tue garde ton stuff et monte en rang | |
| 0.3 | Horde de zombies | à haut niveau +25 mobs ; composition qui dépend de la menace ; plusieurs élites, toujours un chef au-dessus des autres |
| 0.3 | Régiment de squelettes, infestation (avec poissons d'argent : « infestation d'insectes ») | |
| 0.3 | Siège, festin, brèche du Nether, lune de sang, revanche, éclipse | « tous les événements ok » |
| 0.3 | Événement secret extrêmement rare et dur (le Dévoreur des Profondeurs) | demandé explicitement |
| 0.4 | Rubis : plus rare que le diamant, seulement dans la deepslate des grandes grottes ; armure entre diamant et netherite (sans ses bonus), plus facile à enchanter, bonus de force ; outils moins solides que la netherite mais plus rapides, deepslate en un coup | |
| 0.4.1 | Textures du rubis : outils et armure = textures du diamant recolorées en rouge un peu plus clair ; gemme = rubis **taille carrée** aussi détaillé que le diamant | les outils dessinés à la main étaient « trop brouillon » ; l'ancienne gemme ronde « on dirait un foie » |
| 0.4.1 | Minerai de rubis = vraie deepslate + éclats de rubis, comme les minerais vanilla | une roche redessinée « ferait tache dans les mines » |
| à venir | Table d’enchantement en rubis (les diamants remplacés par des rubis), avec de nouveaux enchantements | idées de l’auteur : **Vampirisme** (chaque monstre tué soigne un peu, épée uniquement), **Fonderie** (pioche : minerais déjà cuits, chaque niveau débloque d’autres minerais), **Aura de glace** (comme Aura de feu mais gèle) |
| à venir | Autres enchantements de la table : **Exécution** (hache), **Venin** (épée), **Ricochet** (arc), **Magnétisme** (outils), **Excavation** (pelle, 3×3), **Timber** (hache, arbre entier), **Green Hand** (houe, récolte et replante), **Second souffle** (plastron), **Envol** (bottes, double saut) | Second souffle : le niveau donne le nombre de cœurs restants (I = 1, II = 2…). Niveaux de Vampirisme, Fonderie et Aura de glace validés, avec leurs incompatibilités (Toucher de soie, Aura de feu) |
| à venir | Réglages de la table en rubis : **seulement les nouveaux** enchantements, tirage au **hasard** comme en vanilla, payés en **éclats d’écho** au lieu du lapis ; codage en 2 lots (lot 1, fait en 0.5.0 : table, Vampirisme, Fonderie, Aura de glace, Venin, Exécution ; lot 2, fait en 0.6.0 : Ricochet, Magnétisme, Excavation, Timber, Green Hand, Second souffle, Envol) |
| 0.6.0 | Réglages du lot 2 : Second souffle III max, recharge 5 min, coûte 25 % de la durabilité (sinon pas de sauvetage) ; Timber 16/48/128 sur les vrais arbres seulement ; Green Hand au clic droit ; Excavation et Timber coupés en s’accroupissant, 1 durabilité par bloc ; Ricochet sur les monstres à 75 % ; Magnétisme prend objets et expérience | |
| 0.7.0 | Incompatibilités : Envol/Chute amortie, Fonderie/Fortune, Exécution/dégâts, Vampirisme/Affilage, Ricochet/Infinité et Tir multiple, un seul « élément » par épée, Second souffle/les 4 Protections. Envol efface au plus 20 blocs de chute. Ricochet sur arc, arbalète et trident (le vrai trident rebondit). Identifiants internes en anglais, affichage français conservé | Magnétisme, Excavation, Timber et Green Hand restent sans limite |
| à venir | Lot 3, idées de l'auteur : **Nyctalope** (casque, I : vision nocturne permanente, touche pour l'éteindre ; pas avec Respiration), **Envol** (élytres, I à III : propulsion d'environ 15/25/35 blocs, 30 de durabilité sans réduction par Solidité, recharge 5 s), **Chargement** (épée, I à III : clic gauche maintenu 1,5 s, ralenti de moitié, dégâts ×1,5/1,75/2 ; pas avec Affilage), **Rapidité** (jambières, I à III : +7/14/20 % ; pas avec Furtivité rapide). L'Envol des bottes devient **Bourrasque** | « Tout est ok pour moi » |
| à venir | Lot 3, suite : **Résonance** (casque, I à III : accroupi et immobile 2 s, monstres à 12/18/24 blocs visibles 3 s à travers les murs, recharge 15 s ; pas avec Nyctalope), **Parade** (bouclier, I à II : blocage dans le dernier ¼ s, renvoie le projectile ou étourdit 1/2 s), **Traque** (arc, arbalète, I à III : une seule cible marquée 6 s, +10/20/30 % de dégâts ; pas avec Ricochet) | validés |
| 0.8.0 | Lot 3 codé en 2 fois (fait en 0.8.0 : Nyctalope, Rapidité, Résonance, Traque ; reste : Envol sur élytres et Bourrasque, Chargement, Parade). Envol : propulsion **depuis le sol** seulement. Chargement : un coup reçu **annule** la charge. Obtention des 7 : table en rubis mais aussi butin, livres et commerce | « Ils peuvent venir de la table de rubis ou alors de butin / livre d'enchantement / trade » |
| 0.9.0 | Fin du lot 3 (Envol sur élytres, Bourrasque, Chargement, Parade). Temps de recharge : infobulle **et** barre sur l'icône. Chargement : le coup part **au relâchement**. Parade : les boss sont étourdis **moitié moins** longtemps | « il n'y a aucun moyen de voir dans combien de temps on peut réutiliser la capacité » |
| 0.10.0 | Chargement au **clic droit** (donc pas de bouclier dans l'autre main), **un palier par niveau**, l'arme se baisse avec un son. Parade : fenêtre plus courte (0,15 s). Élites : **une petite icône** au lieu du nom et des traits | l'affichage de charge « fait plus plugin que mod » ; les messages des élites « sont trop longs » |
| à venir | Idées de l'auteur : **Mineur de veine** (pioche, I à III : 8/16/32 blocs du même minerai ; accroupi : un seul bloc ; 1 durabilité par bloc ; pas avec Fonderie), **Discrétion** (jambières, I à III : repéré de 20/35/50 % moins loin ; frapper l'annule 5 s ; sans effet sur le Warden et l'ennemi juré ; pas avec Rapidité) | « Ok pour les propositions avec mes idées » |
| à venir | **Lien d'âme** (arme, outil ou armure, I : l'objet reste après la mort, l'ennemi juré ne le vole pas ; perd 25 % de durabilité, et tombe à 1 s'il en reste moins ; pas avec Raccommodage) | « tu peux le mettre sur autant d'équipements que tu veux » (pas de limite à un objet). Allonge, Montagnard, Boucher et Endurance ne sont pas retenus, sans avoir été refusés |
| 0.11.0 | Mineur de veine, Discrétion et Lien d'âme codés, obtenus à la table en rubis **et** en butin, livres et commerce. Lien d'âme est le plus rare des trois | « Table et butin » |
| 0.12.0 | Le Dévoreur des Profondeurs a son propre modèle 3D et sa texture : design **mille-pattes cuirassé** (corps long en 8 segments de roche sombre type deepslate avec éclats de minerais, pattes animées en vague, corps qui ondule, pinces, antennes, yeux violets lumineux). Même IA, mêmes stats et même boîte de collision qu'avant | choisi par l'auteur parmi 3 pistes : ver géant, bête de roche, mille-pattes |
| 0.13.0 | Le Dévoreur des Profondeurs passe d'**événement secret** à **boss de nid** : nid souterrain très rare (sous la couche 0, ~1 tous les 1 000 blocs, tous les biomes), parois en « génération ×2 » (charbon, fer, cuivre, redstone, or, lapis doublés ; diamant, émeraude, rubis normaux), boss endormi qui se réveille à 15 blocs ou si on mine un minerai du nid, sans condition de déblocage. Combat porté par l'entité (un /summon donne le vrai boss) : charge + Poison II, enfouissement avec zone qui tremble, ponte de 3 œufs → bébés Dévoreurs, régénération en mangeant les minerais du nid, rage sous 30 % | design validé par l'auteur |
| 0.13.0 | Récompenses du Dévoreur : Mâchoire, beaucoup d'XP, minerais divers, livre **Voracité** (pioche, niveau unique, 1 XP une fois sur 4 par bloc de roche, seulement via ce boss) et trophée **Tête du Dévoreur** (posable au sol ou au mur, pinces qui claquent à la redstone). Plus de Cœur (gardé fonctionnel pour les anciens mondes), plus de netherite, totem ni pommes ; pas de plaques de carapace | choix de l'auteur |
| 0.13.0 | Le Dévoreur (et ses bébés, et la Tête) passe en **rouge rubis** avec des **yeux ambre** ; nom et barre de boss en rouge | demandé par l'auteur |
| 0.14.0 | Le nid du Dévoreur devient une **vraie structure** (`mcextended:nid_devoreur`) au lieu d'une décoration de grotte : trouvable avec `/locate`, même rareté (~1 tous les 1 000 blocs, couches -48 à -14, tout l'Overworld), même forme et mêmes minerais, un seul Dévoreur par nid. Tag `mcextended:nids_devoreur` ajouté pour une future carte au trésor (pas de carte pour l'instant) | demandé par l'auteur |
| 0.15.0 | Combat du Dévoreur retravaillé après test : nid ~35 × 13 blocs avec sol plat (mêmes règles de minerais), **boîtes de collision par segment** (entités invisibles qui renvoient les coups au boss) plutôt qu'une seule grosse boîte, corps qui suit le chemin de la tête, rotation limitée par tick et tour autour du joueur entre les attaques, enfouissement/surgissement animés, régénération limitée à un minerai toutes les 20 s (jamais sous terre, minerais atteignables seulement), ponte toujours à 3 œufs. Bébés inchangés | retours de test de l'auteur |
| 0.15.0 | La pioche **Mâchoire du Dévoreur** n'est plus lâchée ; remplacée par la **Mandibule du Dévoreur**, simple ingrédient (pas d'arme, pas de recette pour l'instant). L'ancienne pioche reste valable dans les mondes existants | choix de l'auteur (d'abord proposée comme arme, puis gardée comme ingrédient) |
| 0.16.0 | Lot 4, idées de l'auteur : **Long bras** (pioche, pelle, hache, I à III : +1/2/3 blocs de portée **pour miner seulement**, ni pose ni ouverture ; pas avec Mineur de veine, Excavation, Timber), **Méga saut** (bottes, I à II : accroupi 3 s puis saut, +2/3 blocs ; **recharge 10 s** ; pas avec Bourrasque ni Chute amortie), **Légèreté** (épée, hache, I à III : vitesse d'attaque +10/20/30 % ; pas avec Chargement, Exécution, Affilage), **Air chaud** (élytres, I à III : s'accroupir en vol plané = poussée de fusée courte/moyenne/longue, recharge 5 min ; pas avec Envol, **reste compatible avec Raccommodage**). Obtenus à la table en rubis et en butin, livres et commerce | choix de l'auteur |
| 0.17.0 | Lot 5, idées de l'auteur : **Lancée** (épée, hache, lance, I à III : accroupi + clic droit, dégâts d'un coup normal, 3 de durabilité ; I reste au sol, II applique les enchantements de l'arme, III revient comme Loyauté ; jamais perdue ; pas avec Chargement ni Légèreté), **Givre** (arc, arbalète, I à II : gel et ralentissement 3/6 s comme Aura de glace ; pas avec Flamme ni Ricochet), **Gourmet** (casque, I à III : nourriture +20/40/60 % ; pas avec Nyctalope), **Photosynthèse** (tout objet, I : **1 point par seconde** au soleil, en plein jour, sans pluie ; pas avec Raccommodage), **Affinité aérienne** (élytres, I à III : +10/20/30 % en vol plané ; va avec Envol et Air chaud), **Monolithe** (armure, I à III : accroupi −15/30/45 % par pièce, **plafonné à 60 %** ; pas avec les Protections ni Rapidité), **Prémonition** (arc, arbalète, I : la cible prévue brille en rouge pour le tireur seul ; pas avec Traque). Malédictions **de fragilité** (usure ×2) et **d'instabilité** (pas d'usure, 1 % de casse par utilisation) : **seulement dans le butin, sans aucune incompatibilité**. Air chaud : son de boule de feu de blaze et flammes. Choix de Claude : arme lancée ramassable par son seul lanceur (comme le trident) ; pluie = temps pluvieux dans tout le monde | choix de l'auteur |
| 0.17.1 | Photosynthèse : les élytres ne se réparent **pas pendant le vol plané** (en vol elles perdent 1 point par seconde, la réparation les rendait inusables de jour) ; 1 point par seconde gardé partout ailleurs | option choisie par l'auteur parmi 3 (garder, exclure le vol plané, ralentir partout) |
| 0.17.2 | Lancée **se charge comme un arc** (accroupi, clic droit maintenu puis relâché ; pose de trident, ralenti ; puissance maximale vers 1 s, rien sous 0,25 s ; mêmes dégâts, 3 de durabilité, délai 0,5 s). La lance vole droite pointe en avant ; l'épée et la hache tournoient puis se plantent pointe en avant. Choix de Claude : se relever annule la charge ; debout, la lance garde son attaque normale | demandé par l'auteur |
| 0.18.0 | Lot 6, idées de l'auteur : **Pêche au trésor** (canne, I à III : 5/10/15 % de trésor du mod — rubis, livre de la table en rubis, éclat d'écho — 5 de durabilité en plus par trésor, aucune embuscade ; pas avec Chance de la mer), **Atterrissage en douceur** (élytres, I à III : −25/50/75 % des chocs en vol, chutes inchangées ; pas avec Affinité aérienne), **Collectionneur** (épée, hache, arc, arbalète, trident, lance, I : butin dans l'inventaire, surplus au sol, XP directe ; pas avec Lancée), **Gourmandise** (plastron, I à II : blessé, 1 point d'XP soigne 0,5/1 PV et est perdu ; pas avec Raccommodage ni Absorption), **Absorption** (plastron, I à III : explosions −40/60/80 %, charge, onde au prochain coup dans les 30 s : recul et 4/6/8 dégâts à 4 blocs ; pas avec Protection contre les explosions, Second souffle, Gourmandise), **Contre nature** (arc, I : flèches sans gravité sur 40 blocs, −15 % ; pas avec Tir multiple, **compatible avec Prémonition**, qui prévoit alors une ligne droite). Choix de Claude : trésors à un tiers chacun ; l'XP donnée par Collectionneur passe aussi par Gourmandise ; l'onde d'Absorption ne déclenche pas les enchantements de l'arme | choix de l'auteur |
| 0.18.1 | Arme lancée (Lancée) dessinée **une seule fois** comme le trident (plus de double rendu en croix), tournée vers la caméra autour de son axe de vol pour rester visible | demandé par l'auteur |
| 0.19.0 | **Pluie d'étoiles filantes** (10 % des nuits claires, tirage à part, pas un combat) ; **vraie météorite une pluie sur 4**, à 40-80 blocs du joueur (jamais dans l'eau, près du lit ni dans un village). Pas de cratère creusé : une **grosse boule de blocs variés** (roche météorique et roche brûlante du mod, basalte, obsidienne, un peu de fer), **peu de ressources** ; **une sur 3 vide**, sinon 2 à 4 minerais d'astérite au cœur (2 fragments chacun) | « je préfèrerais une grosse boule avec différents blocs […] avec principalement pas ou peu de ressources » ; « beaucoup plus rare avec certains astéroïdes qui contiennent rien du tout » |
| 0.19.0 | **Astérite** comme la netherite : lingot = 4 fragments + 4 lingots d'or ; amélioration **du diamant** avec un **modèle d'amélioration en astérite** propre (copie : pierre de l'End + 7 diamants), **trouvé dans l'End** (12 % par coffre de cité, choix de Claude). Armure **entre rubis et netherite** (solidité 11, recul 20 %, durabilité 36) pour que la netherite reste un choix ; outils 2500 / vitesse 10 / épée 9 / hache 10. Bonus : **armure complète insensible au feu et à la lave** (tout feu), **casque : vue claire sous la lave** | la recette avec 4 lingots de netherite par lingot a été jugée trop chère (144 débris antiques pour le set) ; « l'armure est moins bien que la netherite car elle donne un bonus et je veux que la netherite reste un choix ». Bonus « Sous les étoiles » (Résistance I la nuit) refusé |
| à venir | Gemmes à sertir dans les outils | doivent venir d'un minerai rare ou d'un butin très rare |
| à venir | Plusieurs nouveaux minerais, dont certains obtenus **autrement qu'en minant** | |
| à venir | Nouveaux outils : dynamite, sac à dos, grappin… | |

## Refusé (ne pas reproposer tel quel)

| Idée | Raison |
|---|---|
| « Pactes de rubis » (chaque enchantement a un prix) | l’auteur préfère des enchantements simples, dans le style vanilla |
| Enchantements « Chasseur d’élites » et « Pas de braise » (marcher sur la lave) | non retenus |
| Autel d'infusion | « inutile », sauf s'il sert un nouveau type de magie ou d'enchantement |
| Corruption du Vide (jauge qui monte dans l'End) | « inutile et handicapant » |
| Noms uniques générés pour les ennemis jurés (« Brakk, Tueur de… ») | « trop gadget » |
| Boussole de vengeance qui pointe vers l'ennemi juré | « trop gadget » |
| Second souffle incompatible avec Raccommodage | « tout le monde préférera raco » |
| Enchantement « Prospection » (pioche qui indique le minerai proche) | « c'est trop cheaté » |
| Enchantements 21 à 28 (Discorde, Chaînes, Écho, Rancune, Leurre, Lancer, Escalade, Surchauffe) | « aucun […] rien me convainc » |
| Les 20 enchantements en « duels » (1 à 20), dont les 6 d'abord choisis : Onde de choc, Adrénaline, Roulade, Duelliste, Frénésie, Translocation | « aucun des 6 », après un premier « Les 6 conseillés » |
| Élites « stats + traits aléatoires » comme seule identité | « trop générique, trop de mods le font déjà » |

## En pause

- **Élites** : « on garde le principe d'élite de côté, on continuera sûrement plus tard ».
  Piste non choisie à ressortir le moment venu : une mécanique propre à chaque minerai/rang avec un
  outil qui la contre (seau d'eau contre Charbon, hache qui gratte le Cuivre, pioche qui mine la
  carapace Diamant…).

## Idées proposées, en attente de réponse

- Gemmes d'événement (chaque événement donne sa gemme), surenchantement pendant l'éclipse, Filon vivant
  (boss caché dans un filon de rubis), treizième enchantement scellé lâché par le Dévoreur.

- Usages du rubis : surenchantement (dépasser les niveaux max à l'enclume), infusion de la netherite,
  sertissage (premier type de gemme), phare de rubis (réduit la menace autour de la base), balise,
  joaillier, potion de Fureur, pierre à aiguiser.
