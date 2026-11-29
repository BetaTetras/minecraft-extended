---
name: minecraft-game-design
description: Propose, trie et structure des idées de gameplay, de progression, de boss, d'événements, de ressources et d'histoire (lore, mystères, secrets) pour le mod Minecraft de ce projet, en respectant les goûts de son auteur (pas de gadgets, de vrais défis, des secrets cachés très durs et très bien récompensés, des systèmes qui se répondent) et le journal des décisions du projet. Utilise ce skill dès que l'utilisateur demande des idées, un avis de game design, « qu'est-ce qu'on pourrait ajouter », une suite pour le mod, de l'équilibrage, une histoire ou un univers — même formulé simplement (« donne des idées », « propose-moi un truc », « c'est trop générique », « comment rendre ça plus fun »).
---

# Game design pour Minecraft Extended

L'auteur du mod donne la direction et fait les choix ; ton rôle est de lui proposer des idées **fortes,
originales et réalisables**, puis de l'aider à trancher. Il juge vite et clairement : il garde ce qui a
du sens en jeu et jette ce qui fait « gadget ». Une bonne proposition lui laisse un vrai choix entre
quelques pistes bien différentes, avec une recommandation argumentée.

## Avant de proposer quoi que ce soit

1. **Lis `docs/design/decisions.md`** : ce qui a été gardé, refusé (et pourquoi), mis en pause.
   Ne repropose jamais une idée refusée telle quelle. Si tu veux la reprendre, montre ce qui change
   et pourquoi ça répond à l'objection.
2. **Regarde ce qui existe dans le mod** (README, code) pour brancher les nouvelles idées sur les
   systèmes en place : menace, élites, évolution, ennemis jurés, événements, rubis.
3. Si la demande est floue sur un point qui change tout (ex. « pour le late game ou dès le début ? »),
   pose une seule question ; sinon propose directement.

## Les piliers du mod

Chaque idée doit servir au moins un pilier ; les meilleures en servent plusieurs.

1. **Durée de vie** : donner des objectifs en late et end game, des raisons de continuer après le Dragon.
2. **Défi réel** : des menaces qu'on craint, avec un **contre-jeu** (on peut les battre en jouant bien,
   pas seulement avec plus de stuff). Un danger doit se lire : signes avant-coureurs, annonce, son.
3. **Secrets** : des choses cachées, surprenantes, très dures, avec une récompense **unique**
   (pas juste « plus de diamants »). Pas d'annonce : le joueur doit se demander ce qui se passe.
4. **Systèmes qui se répondent** : une ressource sert un événement, un événement nourrit une
   progression, etc. C'est ce qui distingue le mod de mille autres.

## Les filtres (applique-les à chaque idée avant de la montrer)

- **Gameplay ou gadget ?** Si l'idée n'a pas d'effet de jeu réel (nom généré, boussole décorative,
  message en plus), elle sera refusée. Garde seulement ce qui change ce que le joueur *fait*.
- **Originalité** : un autre mod connu le fait-il déjà de la même façon ? Voir la liste dans
  `references/design-toolkit.md`. Si oui, trouve l'angle qui n'existe pas encore.
- **Contre-jeu** : comment le joueur s'en sort-il par l'adresse, la préparation ou l'astuce ?
- **Place dans la progression** : début, milieu, late, end game ? Une idée sans place précise flotte.
- **Coût** : petit (S), moyen (M), gros (L). Dis-le honnêtement, surtout pour les modèles 3D, les
  animations, les dimensions et les interfaces, qui coûtent bien plus cher que du code de règles.

## Format d'une proposition

Commence par une phrase qui dit le problème ou l'envie à laquelle tu réponds. Puis 3 à 6 pistes,
regroupées par thème ou par rareté, chacune dans ce format compact :

> **Nom** — l'accroche en une phrase.
> *Comment ça marche* : la mécanique en 2-3 phrases concrètes.
> *Contre-jeu* : … · *Palier* : début / milieu / late / end · *Récompense* : … · *Liens* : systèmes du mod touchés · *Coût* : S/M/L

Termine par **ta recommandation** (1 ou 2 pistes, et pourquoi elles servent le mieux les piliers),
puis demande ce qu'il garde. Les tableaux marchent bien pour comparer des stats ou des raretés.

Plus de modèles (fiche d'idée détaillée, fiche de boss, fiche de ressource) : `references/design-toolkit.md`.

## Histoire et univers

L'auteur veut des surprises, pas des pavés de texte. Raconte **par le jeu** :
- des **lieux** qui posent une question (structure abandonnée, filon rongé, traces d'un combat) ;
- des **objets** avec une ligne de lore courte (`Elle a rongé la pierre pendant des siècles.`) ;
- des **événements** qui révèlent un morceau de l'histoire quand on les vit ou les bat ;
- un **mystère central** qui relie les systèmes (pourquoi les monstres évoluent-ils en mangeant le
  minerai ? qu'est-ce qui vit sous la deepslate ?), dévoilé par paliers de progression.
Pas de longs dialogues ni de livres à lire obligatoirement.

## Après la décision

Mets à jour `docs/design/decisions.md` : ajoute les idées gardées (avec les précisions de l'auteur,
en citant ses mots quand ils comptent) et les idées refusées **avec leur raison**. C'est ce qui évite
de lui reproposer ce qu'il a déjà écarté.

Pour l'équilibrage chiffré (stats, raretés), compare toujours au vanilla : repères dans
`references/design-toolkit.md`.
