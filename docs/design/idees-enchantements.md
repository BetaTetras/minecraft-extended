# Idées d'enchantements refusées

Aucune de ces idées n'est retenue : voir [decisions.md](decisions.md).

Principe : sur chaque objet, les nouveaux enchantements sont **en concurrence** entre eux et avec ceux qui
existent. On n'en garde qu'un par « duel », donc chaque choix a un prix. Les chiffres sont des
propositions. Coût de développement : S (petit), M (moyen), L (gros).

## Armure

| # | Nom | Objet | Niv. | Effet | Contrepartie / contre-jeu | En concurrence avec | Coût |
|---|---|---|---|---|---|---|---|
| 1 | **Sixième sens** | Casque | I-II | Un battement de cœur retentit quand un monstre qui te vise arrive dans ton dos (6 ou 10 blocs) | Ne montre rien : il faut se retourner | Nyctalope, Résonance | S |
| 2 | **Onde de choc** | Plastron | I-III | Quand ta vie passe sous 30 %, les monstres à 4 blocs sont violemment repoussés | Recharge 60, 50 ou 40 s ; n'inflige aucun dégât | Second souffle | S |
| 3 | **Adrénaline** | Plastron | I-III | Sous 40 % de vie : vitesse d'attaque +10, +20 ou +30 % | Il faut rester blessé pour en profiter | Second souffle, Onde de choc | S |
| 4 | **Roulade** | Jambières | I-II | Deux appuis rapides sur une direction : bond de côté, intouchable 0,3 s | Recharge 8 ou 6 s ; coûte de la faim | Rapidité | M |
| 5 | **Ancrage** | Jambières | I-II | Accroupi : recul réduit de 50 ou 100 % | Accroupi seulement, donc lent | Rapidité, Roulade | S |
| 6 | **Écrasement** | Bottes | I-III | Accroupi en tombant : l'impact blesse les monstres autour, selon la hauteur (max 6, 9 ou 12 dégâts) | Tu subis quand même la moitié de la chute | Bourrasque, Chute amortie | M |
| 7 | **Pas feutrés** | Bottes | I | Tes pas et sauts n'émettent plus de vibrations : capteurs et Warden ne t'entendent pas marcher | Miner, frapper et ouvrir fait toujours du bruit ; coûte de la durabilité | Bourrasque, Agilité aquatique | S |

## Armes

| # | Nom | Objet | Niv. | Effet | Contrepartie / contre-jeu | En concurrence avec | Coût |
|---|---|---|---|---|---|---|---|
| 8 | **Duelliste** | Épée | I-III | +10, +20 ou +30 % de dégâts s'il n'y a qu'un seul monstre à 6 blocs | Inutile en horde | Frénésie, Affilage | S |
| 9 | **Frénésie** | Épée | I-III | Chaque monstre tué : vitesse d'attaque +5, +7 ou +10 %, cumulable 3 fois pendant 5 s | Inutile contre un boss seul | Duelliste, Vampirisme | S |
| 10 | **Riposte** | Épée | I-III | Après un blocage au bouclier, le coup suivant (2 s) fait +25, +40 ou +55 % | Demande un bouclier : impossible avec Chargement | Chargement | S |
| 11 | **Fendoir** | Hache | I-III | Chaque coup sur la même cible lui retire 1, 2 ou 3 points d'armure, jusqu'à 3 coups | Repart de zéro si tu changes de cible | Exécution (ouvrir ou achever) | M |
| 12 | **Longue portée** | Arc, arbalète | I-III | +1, +1,5 ou +2 % de dégâts par bloc de distance, jusqu'à +20, +30 ou +40 % | Aucun bonus à courte portée | Traque, Ricochet | S |
| 13 | **Translocation** | Arc | I | Flèche tirée accroupi : tu te téléportes là où elle se plante | 60 de durabilité, recharge 20 s, 3 cœurs de dégâts | Ricochet, Longue portée, Infinité | M |
| 14 | **Harpon** | Trident | I-III | La cible touchée est tirée vers toi (4, 6 ou 8 blocs) | Les boss ne bougent pas ; peut t'amener un creeper | Ricochet, Loyauté seule reste possible | M |
| 15 | **Charge au bouclier** | Bouclier | I-III | Sprinter puis lever le bouclier : tu fonces et renverses le premier monstre (3, 5 ou 7 dégâts) | Recharge 10 s ; pas de blocage pendant l'élan | Parade | M |

## Outils

| # | Nom | Objet | Niv. | Effet | Contrepartie / contre-jeu | En concurrence avec | Coût |
|---|---|---|---|---|---|---|---|
| 16 | **Élan** | Pioche | I-III | Miner sans s'arrêter accélère peu à peu, jusqu'à +30, +50 ou +70 % | Retombe après 2 s de pause | Efficacité | M |
| 17 | **Garde-lave** | Pioche | I | La lave collée au bloc cassé se fige en obsidienne | 10 de durabilité par source figée | Fortune, Toucher de soie | M |
| 18 | **Éboulement** | Pelle | I | Casser la base d'une colonne de sable ou de gravier casse toute la colonne | 1 de durabilité par bloc | Excavation | S |
| 19 | **Moisson féconde** | Houe | I-III | 15, 25 ou 35 % de chance de doubler la récolte d'un plant | Récolte plant par plant | Green Hand (rendement ou vitesse) | S |
| 20 | **Grosse prise** | Canne à pêche | I-II | La pêche remonte plus souvent des trésors (+2 ou +4 %), mais un Noyé armé peut mordre à la place | Risque d'embuscade (5 ou 10 %) | Chance de la mer, Appât | M |

## Deuxième série (21 à 28), refusée en entier

Celles-ci changent surtout
**la façon de se battre ou de se déplacer**.

| # | Nom | Objet | Niv. | Effet | Contrepartie / contre-jeu | En concurrence avec | Coût |
|---|---|---|---|---|---|---|---|
| 21 | **Discorde** | Arc, arbalète | I-III | Le monstre touché attaque les autres monstres pendant 4, 6 ou 8 s | Recharge 20 s ; sans effet sur les boss ; moitié moins long sur les élites | Traque, Ricochet | M |
| 22 | **Chaînes** | Arbalète | I-III | Relie les deux prochains monstres touchés pendant 6 s : l'autre subit 30, 45 ou 60 % des dégâts du premier | Les deux doivent être à moins de 10 blocs ; il faut toucher deux fois | Discorde, Ricochet, Traque | M |
| 23 | **Écho** | Épée | I-III | Une seconde après ton coup, il se répète au même endroit à 40, 60 ou 80 % | Ne touche que ce qui est encore (ou arrivé) à cet endroit | Duelliste, Frénésie, Affilage | M |
| 24 | **Rancune** | Plastron | I-III | 20, 30 ou 40 % des dégâts reçus sont mis en réserve et ajoutés à ton prochain coup | Réserve perdue après 5 s, plafonnée à 10 dégâts | Second souffle, Onde de choc, Adrénaline | S |
| 25 | **Leurre** | Plastron | I-II | S'accroupir deux fois laisse un double de toi qui attire les monstres 4 ou 6 s | Recharge 45 s ; les boss ne se font pas avoir | les autres enchantements de plastron | L |
| 26 | **Lancer** | Hache | I-III | Clic droit : la hache part à 8, 12 ou 16 blocs et revient | Tu es désarmé pendant le vol ; 3 de durabilité par lancer. Existe déjà dans d'autres mods | Exécution | L |
| 27 | **Escalade** | Bottes | I-II | Accroupi contre un mur : tu t'y accroches 3 ou 5 s, et tu peux sauter depuis la paroi | Retombe ensuite ; il faut toucher le sol pour recommencer | Bourrasque, Chute amortie | M |
| 28 | **Surchauffe** | Pioche | I-III | Après 30, 24 ou 18 blocs minés à la suite, le suivant explose en 3×3×3 et laisse tomber les blocs | La chauffe retombe après 3 s de pause ; 10 de durabilité par explosion | Efficacité | M |
