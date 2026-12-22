# Assets provisoires Soulgrave (lot D)

Tout est remplaçable sans toucher au code (même nom de fichier = remplacement).

| Fichier | Rôle | À remplacer par |
|---|---|---|
| `textures/block/grave_level_1..5.png` | texture de la tombe par niveau | textures 16x16 (ou autres) définitives |
| `models/block/grave_level_1..5.json` | cube simple (`cube_all`) | vrais modèles 3D (pierre tombale) ; garder les noms ou éditer `blockstates/grave.json` |
| `blockstates/grave.json` | variante par `level=1..5` | idem (rotation/facing possible si lot A ajoute une propriété) |
| `textures/item/*.png` | grave_key, master_key, death_compass, recall_tablet, soul_fragment | icônes définitives |
| `models/item/*.json`, `items/*.json` | modèles d'objets (`items/` = format 1.21.4+) | ex. boussole animée : `range_dispatch` dans `items/death_compass.json` |
| `textures/particle/grave_ambient.png`, `particles/grave_ambient.json` | particule d'ambiance | sprite définitif |
| `lang/en_us.json`, `lang/fr_fr.json` | textes | ajouter d'autres langues |

Les sons ne sont pas fournis (sons vanilla réutilisés). Pas de `pack.mcmeta` : inutile pour les ressources d'un mod Fabric.
