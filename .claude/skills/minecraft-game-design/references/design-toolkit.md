# Boîte à outils de game design

## Sommaire
1. Mods connus (pour ne pas les refaire)
2. Repères d'équilibrage vanilla (1.21.11)
3. Fiches modèles
4. Générer des idées quand on bloque

## 1. Mods connus (pour ne pas les refaire)

Si une idée ressemble à l'un de ces mods, trouve un angle qu'ils n'ont pas.

| Mod | Ce qu'il fait déjà |
|---|---|
| Champions, Infernal Mobs | mobs élites avec affixes aléatoires et stats en plus |
| Scaling Health | difficulté qui monte avec le temps et la vie du joueur |
| Apotheosis | gemmes à sertir, affixes sur le butin, enchantements au-delà du max, boss aléatoires |
| Twilight Forest | dimension d'aventure avec boss en progression |
| L_Ender's Cataclysm, Bosses of Mass Destruction, Mowzie's Mobs | boss animés spectaculaires |
| Ice and Fire | dragons, créatures mythologiques |
| Alex's Mobs | grande faune variée |
| Sophisticated Backpacks, Traveler's Backpack | sacs à dos |
| Create | mécanismes et automatisation |

Attention : le **surenchantement** et les **gemmes** existent dans Apotheosis. Pour les faire chez
nous, lie-les à ce qui est propre au mod (rubis des grottes, Dévoreur, évolution des élites, menace).

## 2. Repères d'équilibrage vanilla (1.21.11)

| Repère | Valeur |
|---|---|
| Diamant (outils) | durabilité 1561, vitesse 8, +3 dégâts, enchantabilité 10 |
| Netherite (outils) | durabilité 2031, vitesse 9, +4 dégâts, enchantabilité 15 |
| Armure diamant / netherite | protection 20, solidité 8 / 12, netherite +recul 40 %, immunité lave |
| Enchantabilité armure | cuir 15, or 25, diamant 10, netherite 15 |
| Joueur | 20 PV, 1 dégât de base |
| Zombie | 20 PV, 3 dégâts (normal) |
| Diamants générés | ~24 blocs par chunk, mais presque tous enfouis (~0,2 visible par chunk) |
| Rubis (mod) | ~0,1 bloc par chunk, presque tous visibles dans les grandes grottes |
| Débris antiques | ~1,7 par chunk dans le Nether |
| Casser un bloc d'un coup | vitesse d'outil ≥ dureté × 30 (pierre 1,5 → 45 ; deepslate 3 → 90) |

Règle de pouce : un matériau « entre le diamant et la netherite » doit avoir un avantage net
**et** un inconvénient net, sinon il remplace l'un des deux au lieu de s'ajouter.

## 3. Fiches modèles

### Fiche d'idée détaillée (quand l'auteur a choisi une piste)

```
## <Nom>
Accroche : …
Piliers servis : durée de vie / défi / secret / systèmes
Boucle de jeu : ce que le joueur fait, minute par minute
Contre-jeu : …
Palier : …
Récompense : … (pourquoi elle est désirable et unique)
Liens avec le mod : …
Risques : (frustration, abus, farm automatique, conflits avec d'autres mods)
Réglages : les chiffres à ajuster et leur valeur de départ
Coût : S / M / L, et ce qui coûte le plus (modèle, animation, UI, monde…)
```

### Fiche de boss / défi

```
Signes avant-coureurs : comment on sent qu'il arrive
Phases : 1 (…), 2 sous X % (…), 3 sous Y % (…)
Attaques lisibles : chaque attaque dangereuse est annoncée (son, particules, délai)
Contre-jeu : la faiblesse ou la stratégie qui récompense l'adresse
Échec : que se passe-t-il si le joueur meurt (fuite, revanche, montée en puissance…)
Récompense unique : …
```

### Fiche de ressource

```
Où : (biome, couche, structure, butin, événement…) et pourquoi là
Rareté : comparée au diamant et aux débris antiques
Comment on l'obtient : (minage, combat, échange, événement, transformation…)
Usages : au moins 2 usages différents, dont un qui ne soit pas de l'équipement
Place dans la progression : …
```

## 4. Générer des idées quand on bloque

- **Inverser un rôle** : et si c'étaient les monstres qui minaient ? (→ évolution par le minerai)
- **Donner une conséquence à l'échec** : mourir crée quelque chose (→ ennemis jurés)
- **Réutiliser un système existant ailleurs** : la menace pourrait-elle aussi affecter le commerce,
  la météo, les structures ?
- **Rendre visible une règle cachée du jeu** : la difficulté régionale existe en vanilla mais
  personne ne la voit (→ menace affichée par `/elite menace`).
- **Faire d'un objet commun un objet rare dans un contexte** : un bloc banal qui devient précieux
  pendant un événement.
- **Cacher la récompense derrière une question** : pourquoi ce filon est-il rongé ? qui l'a mangé ?
