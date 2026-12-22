# Soulgrave – Données et assets par version

Base = `src/main/resources` (format **26.2**, charge en CI). Overlays = `versions/<mc>/src/main/resources/` (même organisation que les chemins de la base : un fichier de même chemin REMPLACE celui de la base). Kaldrith (référence) n'a **pas** de dossiers overlay : il filtre par `exclude(...)` dans `processResources` (`biomeFormatOk`) et prévoit « un dossier de ressources par nœud » (docs/MULTIVERSION.md) sans l'avoir encore créé → on retient donc `versions/<mc>/src/main/resources/` (chemin du plan §4).

## Contrat pour l'agent build
- Ajouter `versions/<mc>/src/main/resources` au sourceSet `main` quand le dossier existe (jalons : 1.21.1, 1.21.4 ; 1.21.11, 26.1.2, 26.2, 26.3 = **pas d'overlay**).
- Les overlays écrasent des fichiers de la base : dans `processResources`, `duplicatesStrategy = DuplicatesStrategy.INCLUDE` avec l'overlay copié EN DERNIER (le dernier gagne) ; plus sûr : `exclude` dans la base les chemins listés ci-dessous « remplacé par overlay ».
- **Suppressions** (un overlay ne sait pas supprimer) : pour 1.21.1, `exclude("assets/soulgrave/items/**")` dans `processResources` (comme Kaldrith pour les biomes).
- Dossiers de données : le **singulier** (`recipe`, `loot_table`, `advancement`, `tags/item`, `tags/block`) vaut dès **1.21** (wiki, snapshot 24w21a) : donc **pas** de dossiers pluriels pour 1.21.1 (contrairement à l'hypothèse de départ). Aucune renommage de dossier nécessaire.

## Tableau fichier × jalon
Confiance : H = vérifié (wiki/plan), M = connaissance générale cohérente, B = à tester.

| Fichier (base) | 1.21.1 | 1.21.4 | 1.21.11 | 26.1.2 / 26.2 / 26.3 |
|---|---|---|---|---|
| `data/soulgrave/recipe/*.json` (4) | **overlay** : ingrédients `{"item":…}` (ancien format ; `result.id`+`count` inchangé) — H (1.21.2 « simplified ingredients », 24w33a) | base (chaînes) — H | base — H | base — H |
| `data/soulgrave/loot_table/**` (3) | base — M | base — M | base — M | base |
| `data/soulgrave/enchantment/*.json` (6) | base (champs 1.21 : description, supported_items, weight, max_level, min/max_cost, anvil_cost, slots, effects) — M | base — M | base — M | base |
| `data/**/tags/{item,block,enchantment}/**` | base — M (réfs `#minecraft:enchantable/equippable|durability|mining|foot_armor|armor`, `trimmable_armor` : B pour 1.21.1) | base | base | base |
| `data/soulgrave/advancement/root.json` | **overlay** : `background` = `minecraft:textures/gui/advancements/backgrounds/stone.png` — H | **overlay** idem — H | base : `minecraft:gui/advancements/backgrounds/stone` — H (≥1.21.5, 25w04a) | base |
| `data/soulgrave/advancement/*.json` (autres) | base — M | base | base | base |
| `assets/soulgrave/items/*.json` (6) | **à exclure** (inutile avant 1.21.4) | base — H | base | base |
| `assets/soulgrave/models/item/death_compass.json` | **overlay** : `overrides` prédicat `angle` vers `minecraft:item/compass_XX` — B | base (inutilisé : `items/` prime) | base | base |
| `assets/soulgrave/models/item/*` autres, `models/block`, `blockstates`, `textures`, `particles`, `lang` | base — H | base | base | base |

**Modifié dans la base** : `advancement/root.json` passe au format `background` ≥1.21.5 (l'ancien `textures/…png` donnait une texture manquante dès 1.21.5 ; ne bloque pas le chargement, d'où l'absence d'erreur en CI).

## Fichiers créés
- `versions/1.21.1/src/main/resources/data/soulgrave/recipe/{death_compass,grave_key,recall_tablet,soul_fragment}.json`
- `versions/1.21.1/src/main/resources/data/soulgrave/advancement/root.json`
- `versions/1.21.1/src/main/resources/assets/soulgrave/models/item/death_compass.json`
- `versions/1.21.4/src/main/resources/data/soulgrave/advancement/root.json`

Hors périmètre / à coordonner : le prédicat `angle` de 1.21.1 n'existe que pour `Items.COMPASS` (vanilla) → le Java client doit enregistrer `ItemProperties.register(<item>, "angle", …)` pour `death_compass` en 1.21.1, sinon l'aiguille reste fixe (retomber sur la texture de base).
