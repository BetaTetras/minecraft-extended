# Où ranger les textures (Fabric, Minecraft 1.21.11)

`<modid>` = `mcextended` dans ce projet. Racine des ressources : `src/main/resources/assets/<modid>/`.

## Objet simple (ex. `ruby`)

| Fichier | Contenu |
|---|---|
| `textures/item/ruby.png` | la texture 16×16 |
| `models/item/ruby.json` | `{"parent": "minecraft:item/generated", "textures": {"layer0": "<modid>:item/ruby"}}` |
| `items/ruby.json` | `{"model": {"type": "minecraft:model", "model": "<modid>:item/ruby"}}` |

Pour un **outil ou une arme** (tenu en diagonale dans la main), le modèle utilise
`"parent": "minecraft:item/handheld"`.

## Bloc (ex. `ruby_block`)

| Fichier | Contenu |
|---|---|
| `textures/block/ruby_block.png` | texture 16×16 qui se raccorde |
| `models/block/ruby_block.json` | `{"parent": "minecraft:block/cube_all", "textures": {"all": "<modid>:block/ruby_block"}}` |
| `blockstates/ruby_block.json` | `{"variants": {"": {"model": "<modid>:block/ruby_block"}}}` |
| `items/ruby_block.json` | `{"model": {"type": "minecraft:model", "model": "<modid>:block/ruby_block"}}` |

## Armure

| Fichier | Contenu |
|---|---|
| `textures/item/ruby_helmet.png` … | les 4 icônes 16×16 |
| `textures/entity/equipment/humanoid/ruby.png` | couche 64×32 : casque, plastron, bras, bottes |
| `textures/entity/equipment/humanoid_leggings/ruby.png` | couche 64×32 : jambières |
| `equipment/ruby.json` | `{"layers": {"humanoid": [{"texture": "<modid>:ruby"}], "humanoid_leggings": [{"texture": "<modid>:ruby"}]}}` |

Le nom `ruby` du fichier `equipment` doit correspondre à l'`EquipmentAsset` déclaré dans le code
(`ResourceKey.create(EquipmentAssets.ROOT_ID, id("ruby"))`).

### Patron 64×32 (repères pour retoucher une couche)

Pour un pavé de largeur `w`, hauteur `h`, profondeur `d` dont le patron commence en `(u, v)` :

| Face | Position | Taille |
|---|---|---|
| dessus | `(u+d, v)` | `w × d` |
| dessous | `(u+d+w, v)` | `w × d` |
| droite | `(u, v+d)` | `d × h` |
| devant | `(u+d, v+d)` | `w × h` |
| gauche | `(u+d+w, v+d)` | `d × h` |
| dos | `(u+2d+w, v+d)` | `w × h` |

| Partie | (u, v) | w × h × d | Couche |
|---|---|---|---|
| Tête (casque) | (0, 0) | 8 × 8 × 8 | humanoid |
| Corps (plastron) | (16, 16) | 8 × 12 × 4 | humanoid ; bas du corps dans humanoid_leggings |
| Bras (plastron) | (40, 16) | 4 × 12 × 4 | humanoid (le bras gauche est le miroir du droit) |
| Jambes | (0, 16) | 4 × 12 × 4 | bottes = bas des jambes dans humanoid ; jambières dans humanoid_leggings |

## Noms affichés

Dans `lang/fr_fr.json` et `lang/en_us.json` : `item.<modid>.ruby`, `block.<modid>.ruby_block`.
