# Assets Soulgrave

Modèles et textures originaux, créés pour le mod. Format commun à Minecraft 1.21.1 → 26.3 : rotations sur un seul axe
(−45 / −22,5 / 0 / 22,5 / 45), planches 32×32 opaques, 1 pixel de texture = 1 unité de modèle, ni `render_type` ni `light_emission`.

| Fichiers | Rôle |
|---|---|
| `models/block/grave_level_1..5.json` | les cinq tombes, façade au nord, stèle à l'arrière |
| `textures/block/grave_level_N.png`, `_b.png`, `_c.png` | planches de chaque tombe (`_b`, `_c` = suite quand la première est pleine) |
| `blockstates/grave.json` | 20 variantes `facing=…,level=…` (y = nord 0, est 90, sud 180, ouest 270) |
| `models/item/grave.json` | tombe de niveau 1 en inventaire et en main |
| `models/item/{grave_key,master_key,recall_tablet,soul_fragment}.json` | objets 3D + bloc `display` ; textures du même nom dans `textures/item/` |
| `models/item/death_compass_base.json` | parent commun de la boussole : textures et `display`, sans géométrie |
| `models/item/death_compass_00..15.json` | 16 directions de l'aiguille, sens horaire, 00 = cible droit devant |
| `models/item/death_compass.json` | alias de `_00` (base) ; remplacé en 1.21.1 par `versions/1.21.1/…`, qui choisit la direction par `overrides` / `angle` |
| `items/*.json` | définitions 1.21.4+ ; `death_compass` = `range_dispatch` sur `minecraft:compass` (mêmes seuils) |
| `textures/particle/grave_ambient.png` | feu follet 8×8 (transparence permise ici) |

Volumes à garder en phase avec la hitbox Java : tertre x 0–16, y 0–3, z 0–16 ; stèle x 2–14, y 3–16, z 10–15.

## Ouvrir dans Blockbench

1. *File > Open Model*, choisir un JSON de `models/block` ou `models/item` (format *Java Block/Item*).
2. Garder l'arborescence `assets/soulgrave/…` intacte : les textures se chargent seules. Sinon, les glisser depuis `textures/`.
3. Les pièces sont nommées et rangées par groupes (stèle, bougies, panneton…). Onglet *Display* pour les poses en main.
4. Pour la boussole, ouvrir `death_compass_00.json` ; `_base` n'a pas de géométrie.

## Régénérer (facultatif)

Les scripts sont dans `tools/models/` (hors du jar, Python 3 + numpy + Pillow) :

- `python3 tools/models/build_models.py` réécrit modèles, textures, blockstate et `items/` : **il écrase les retouches faites à la main dans Blockbench** ;
- `python3 tools/models/validate.py` vérifie bornes, angles, UV, densité, opacité, faces superposées et références ;
- `python3 tools/models/preview.py sortie.png` refait la planche de présentation.

Formes : `graves.py` et `items.py`. Palette et motifs : `art.py`.
