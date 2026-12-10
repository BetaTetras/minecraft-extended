# Minecraft Extended — consignes pour Claude

Mod Fabric pour Minecraft **1.21.11**, entièrement codé par Claude. L'auteur donne les idées et fait les choix.
Réponds toujours **en français**, simplement (l'auteur débute en modding).

## Règles de l'auteur

- **Tests : uniquement les nouveautés.** Ne relance pas toute la suite de tests en jeu. Teste seulement ce
  qui vient d'être ajouté ou modifié (voir « Tester une seule partie » plus bas).
- **Pose des questions** si une demande manque d'informations ou de contexte, plutôt que de deviner.
- **Aucune capture d'écran ni image** dans les réponses. L'auteur teste lui-même en jeu ; n'en montre une
  que s'il la demande. Évite aussi d'en prendre pour toi-même sauf si un contrôle visuel est indispensable.

## Contexte technique

- Mappings Mojang (`Identifier`, pas `ResourceLocation` ; certaines classes sont dans des sous-paquets,
  ex. `monster.zombie.Zombie`). Vérifie un nom douteux avec `javap` sur le jar dans `.gradle/loom-cache`.
- **Loom 1.17.21 + Gradle 9.5.1** : Loom 1.18+ exige Java 25. JDK 21 installé ici :
  `export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-21.0.13.10002-hotspot"` (pas dans le PATH).
- `./gradlew build` → `build/libs/minecraft-extended-<version>.jar` (version dans `gradle.properties`).
- Code : `src/main/java/com/mcextended/` → `elite/` (élites, menace, évolution, ennemis jurés, commandes),
  `event/` (événements aléatoires), `boss/` (Dévoreur des Profondeurs : boss, nid, bébés, tête), `knight/` (Chevalier déchu : arcs en ruine, boss, lames spectrales), `kraken/` (Calamar géant de l'End : île, boss caché, tentacules), `ruby/` (rubis), `meteor/` (météorites, astérite, lanterne d'étoile), `arrow/` (pépites, pointes et flèches en matériaux), `capture/` (orbe d'âme), `cage/` (cage récupérée, élixir d'éveil), `reinforce/` (enclume en netherite et renforcement), `enchant/` (table en rubis et enchantements), `mixin/`.

## Tester une seule partie

Les tests en jeu (`./gradlew runClientGameTest`, ~1 min par partie) sont dans `src/gametest/` :
`EliteClientGameTest`, `EventClientGameTest`, `RubyClientGameTest`, `EnchantClientGameTest`, `BossClientGameTest`, `MeteorClientGameTest`, `ArsenalClientGameTest` (lances, flèches, lanterne), `CaptureClientGameTest` (orbe d'âme), `ReinforceClientGameTest` (renforcement), `CageClientGameTest` (cage récupérée, élixir), `KnightClientGameTest` (Chevalier déchu, L'âme spectrale), `KrakenClientGameTest` (Calamar géant de l'End). Pour n'en lancer qu'une, retire
temporairement les autres de `src/gametest/resources/fabric.mod.json` (entrée `fabric-client-gametest`),
puis remets-les. Pour une nouveauté, ajoute un test ciblé dans la classe concernée.
Dans `EnchantClientGameTest`, `./gradlew runClientGameTest -PonlyNew` ne lance que les tests du dernier lot
(`testLot6`) : pour un nouveau lot, remplace ce que fait cette méthode. Dans `ReinforceClientGameTest`, `-PonlyNew` ne lance que les tests des secrets.
Résultats : `grep "mcextended-test\]\|ÉCHEC" build/run/clientGameTest/logs/latest.log`.

## Installer dans le jeu (seulement si l'auteur le demande)

Dossier : `%APPDATA%\.minecraft\mods`. Minecraft doit être fermé (sinon le jar est verrouillé).
Supprime l'ancienne version de `minecraft-extended-*.jar` avant de copier la nouvelle (deux versions = plantage).

## Documentation à tenir à jour

- `CHANGELOG.md` : une entrée courte par version.
- `README.md` : le détail (chiffres, commandes).
- `docs/design/decisions.md` : idées gardées / refusées et pourquoi — à lire avant de proposer une idée.
- Skills du projet : `minecraft-game-design` (idées) et `minecraft-textures` (textures).

## Git

Une branche par fonctionnalité ; fusion dans `main` et envoi sur GitHub (`origin`) uniquement quand
l'auteur le demande. Commits en français.

## Économiser le contexte

- Filtre toujours les sorties de commandes : `./gradlew build -q 2>&1 | tail -30`, `javap ... | grep <nom>`.
  Ne lis jamais un log entier, uniquement le grep indiqué plus bas.
- Ne lis pas README.md, CHANGELOG.md ou decisions.md en entier : cherche avec Grep puis lis seulement
  la section utile.
- Un fil = une fonctionnalité. Quand c'est terminé et committé, on repart sur un nouveau fil.
