# Soulgrave – Plan multi-versions (1.21.1 → 26.3) avec Stonecutter

Rédigé le 2026-12-22. Légende : **[V]** = vérifié par une source citée ; **[NV]** = non vérifié (mémoire/déduction, à contrôler avant de coder).
Limite de la recherche : maven.fabricmc.net, plugins.gradle.org, maven.kikugie.dev et les docs Stonecutter n'étaient pas accessibles en direct depuis le sandbox ; les versions Fabric API viennent d'un résumé de `maven-metadata.xml` via WebFetch (à reconfirmer sur https://fabricmc.net/develop).

## 1. Versions Minecraft existantes (source : https://meta.fabricmc.net/v2/versions/game, lu le 2026-12-22) [V]

Releases stables listées : 1.21, 1.21.1, 1.21.2, 1.21.3, 1.21.4, 1.21.5, 1.21.6, 1.21.7, 1.21.8, 1.21.9, 1.21.10, 1.21.11, puis **26.1, 26.1.1, 26.1.2, 26.2, 26.3, 26.4, 26.4.1** (numérotation « 26.N.patch » : année 2026 + n° de drop). **26.3 est une release stable** (blog Fabric du 2026-09-15 : https://fabricmc.net/2026/09/15/263.html) ; 26.4 / 26.4.1 existent déjà (blog 2026-12-08 : https://fabricmc.net/2026/12/08/264.html). Il n'y a pas de 26.0.

| MC | Fabric API (dernière vue) [V*] | Java | Plugin Loom | Mappings |
|---|---|---|---|---|
| 1.21.1 | 0.116.19+1.21.1 | 21 [NV] | `fabric-loom` / `net.fabricmc.fabric-loom-remap` (1.7+ [NV]) | Mojmap (`loom.officialMojangMappings()`) |
| 1.21.2 / 1.21.3 | 0.106.1+1.21.2 / 0.114.1+1.21.3 | 21 | Loom 1.8 recommandé pour 1.21.2 (https://fabricmc.net/2024/10/14/1212.html) [V] | idem |
| 1.21.4 | 0.119.4+1.21.4 | 21 | remap | idem |
| 1.21.5 / 1.21.6 | 0.128.2+1.21.5 / +1.21.6 | 21 | remap | idem |
| 1.21.7 / 1.21.8 | 0.129.0+1.21.7 / 0.136.1+1.21.8 | 21 | remap | idem |
| 1.21.9 / 1.21.10 / 1.21.11 | 0.134.1 / 0.138.4 / 0.141.7 | 21 | remap | idem (1.21.11 = dernière version obfusquée) [V] |
| 26.1 / 26.1.1 / 26.1.2 | 0.145.1 / 0.145.4 / 0.155.5 | **25** [V] | `net.fabricmc.fabric-loom` (Loom 1.15, Gradle 9.4.0 à l'époque) [V] | **aucun** (jeu non obfusqué) |
| 26.2 | 0.161.2+26.2 | 25 | Loom 1.17 (projet actuel) | — |
| 26.3 | 0.170.0+26.3 | 25 | **Loom 1.17, Gradle 9.6.0, Loader 0.19.5** [V] (blog 26.3) | — |
| 26.4 / 26.4.1 | 0.169.4+26.4 / 0.170.0+26.4.1 | 25 | docs Fabric 26.x | — |

Fabric Loader : dernier stable listé par meta = **0.20.1** (0.19.x marqués non stables) [V]. Valeur sûre à pinner : 0.19.5 pour 26.3 (blog) ; 0.19.3 reste ce que le projet utilise.
(*) NB : la table du projet (`fabric_api_version=0.155.2+26.2`) est plus ancienne que la dernière 26.2 vue (0.161.2) ; les chiffres exacts par version sont à reprendre sur fabricmc.net/develop.
Java par version 1.21.x = 21 [NV, connaissance générale] ; 26.1+ = Java 25 minimum pour la JVM Gradle [V].

**Rupture de build majeure** [V] (https://docs.fabricmc.net/develop/loom/) : `net.fabricmc.fabric-loom` = versions non obfusquées (≥26.1), `net.fabricmc.fabric-loom-remap` = versions obfusquées (≤1.21.11), `fabric-loom` = legacy. Pour ≥26.1 : `implementation` au lieu de `modImplementation`, `jar` au lieu de `remapJar`, pas de ligne `mappings`. Pour ≤1.21.11 : `mappings loom.officialMojangMappings()`, `modImplementation`, `remapJar`. Les noms Mojang sont identiques des deux côtés (sauf renommages Mojang listés plus bas), donc le code reste partageable.

## 2. Jalons proposés (6 + 1 optionnel)

| # | Jalon (build cible) | Couvre (jar unique) | Justification (rupture qui impose une branche) |
|---|---|---|---|
| J1 | **1.21.1** (Java 21) | 1.21 – 1.21.1 [NV, mêmes API] | Avant 1.21.2 : pas de `setId` sur `Item.Properties`, recettes/ingrédients anciens, pas d'`items/*.json`, `dropAllDeathLoot(DamageSource)` sans `ServerLevel`. |
| J2 | **1.21.4** (Java 21) | 1.21.4 seul sûr ; 1.21.2–1.21.3 = compat probable pour le code mais **pas** pour les assets (`items/*.json` n'arrive qu'en 1.21.4) → soit jar J2b séparé, soit on ne les supporte pas [NV] | 1.21.2 apporte registry-key obligatoire, recettes registre, `ServerLevel` dans death loot ; 1.21.4 apporte les client item models. |
| J3 | **1.21.11** (Java 21) | 1.21.5 – 1.21.11 **à tester** (jar remappé intermediary ; 1.21.5 change composants/NBT/tags, 1.21.6 GUI, 1.21.9–1.21.11 renommages) [NV]. Si ça casse, ajouter J3b = 1.21.8. | Dernière version obfusquée ; tout ce qui précède 26.1 se build avec `-remap`. `ResourceLocation→Identifier` arrive ici (voir §3). |
| J4 | **26.1.2** (Java 25, non obfusqué) | 26.1 – 26.1.2 [NV, patchs = hotfix] | Première version non obfusquée : plugin Loom différent, plus de remap, `ItemGroupEvents→CreativeModeTabEvents`, `HudRenderCallback` supprimé, ID mod `fabric` retiré [V blog 26.1]. |
| J5 | **26.2** (Java 25) | 26.2 | Version actuelle du projet (compile et tourne). Gardée comme branche de référence. |
| J6 | **26.3** (Java 25) | 26.3 (et à tester : 26.4/26.4.1) | « Changes that will affect most mod developers » + suppressions d'API (blog 26.3) [V, détail non lu]. Sans binaire compat garanti avec 26.2 (jeu non obfusqué = pas de couche intermédiaire) [NV]. |

Optionnel J7 : 26.4.1 (existe déjà, Fabric API 0.170.0+26.4.1). Recommandation : faire J6 puis tester le jar 26.3 sur 26.4 avant d'ajouter une cible.

## 3. Points de rupture concrets pour Soulgrave

Le code actuel utilise (comptage grep) : `Identifier` (30), `sendSystemMessage` (17), `Codec`/`StreamCodec`, `SavedData`/`SavedDataType` (3), `PayloadTypeRegistry` (4), `ServerPlayerEvents`, `ServerLivingEntityEvents`, `CreativeModeTabEvents`, `DataComponents`, `setId(` (3), mixin `LivingEntityDeathLootMixin` ciblant `dropAllDeathLoot` (2), GameTests (`GameTestHelper`).

| Point | Change à | Ancien → nouveau | Source |
|---|---|---|---|
| Dossiers de données au singulier | **1.21** (déjà vrai en J1) | `recipes→recipe`, `loot_tables→loot_table`, `advancements→advancement`, `tags/items→tags/item`, `tags/blocks→tags/block` | https://docs.neoforged.net/primer/docs/1.21/ [V] → les JSON actuels de Soulgrave (déjà au singulier) valent pour J1+ |
| Enchantements data-driven | 1.21 | `data/<ns>/enchantment/*.json` + tags `enchantment/*` | primer 1.20.6→1.21 [NV détail ; fait connu] ; compatible J1+ |
| `ResourceLocation` → `Identifier` | **1.21.11** | `ResourceLocation.fromNamespaceAndPath/parse` → `Identifier.…` (mêmes méthodes) | https://docs.neoforged.net/primer/docs/1.21.11 + https://neoforged.net/news/21.11release/ [V] ; le projet utilise déjà `Identifier` → **J1/J2 doivent reconvertir en `ResourceLocation`** (et 1 occurrence résiduelle de `ResourceLocation` dans les sources à vérifier). Solution Stonecutter : swap `Identifier` ↔ `ResourceLocation` ou classe utilitaire `Ids`. |
| `critereon` → `criterion` (package advancements) | 1.21.11 | `net.minecraft.advancements.critereon` → `…criterion` | primer 1.21.11 [V] |
| `Item.Properties#setId(ResourceKey)` obligatoire | **1.21.2** | avant : `new Item(new Item.Properties())` ; après : `.setId(ResourceKey.create(Registries.ITEM, id))` (sinon `NullPointerException: Item id not set`) ; idem `BlockBehaviour.Properties.setId` | https://neoforged.net/news/21.2release/ , https://docs.neoforged.net/docs/1.21.3/items/ [V] ; le projet a 3 `setId(` → condition `>=1.21.2`. Pour les blocs-items : `useBlockDescriptionPrefix` [NV]. |
| Recettes : format + Ingredient | **1.21.2** | recettes par registre, `Ingredient` refondu ; JSON recette : `"result": {"id": …}`, ingrédients en holder set (`"minecraft:apple"` / `["a","b"]` / `"#tag"`) ; shaped : `key` → ingrédient simple | primer 1.21.2 (https://docs.neoforged.net/primer/docs/1.21.2) [V pour le principe ; détail des champs exact par recette = NV] → **jeux de JSON séparés** (voir §4). Recettes de Soulgrave : recall_tablet, soul_fragment, grave_key, death_compass. |
| Modèles d'objets `assets/<ns>/items/*.json` | **1.21.4** | avant : `models/item/x.json` seul suffisait ; depuis : fichier client item `items/x.json` (`{"model":{"type":"minecraft:model","model":"ns:item/x"}}`) obligatoire | https://docs.neoforged.net/primer/docs/1.21.4 [V]. Le projet a déjà `items/*.json` → à **exclure** pour J1 et J2b (inoffensifs mais inutiles). |
| `dropAllDeathLoot` | **1.21.2** | 1.21.1 : `dropAllDeathLoot(DamageSource)` ; ≥1.21.2 : `dropAllDeathLoot(ServerLevel, DamageSource)` | déduit de patchs Paper (appels `dropAllDeathLoot(worldserver, damageSource)` en ≥1.21.2 ; `dropFromLootTable(damageSource, …)` en 1.21.1) [PARTIEL] → **la méthode existe en 1.21.1 mais la signature du mixin diffère** ; vérifier sur mappings.dev avant de coder. 2 mixins à dupliquer via conditions. |
| `ItemGroupEvents` → `CreativeModeTabEvents` | **26.1** (Fabric API) | ≤1.21.11 : `ItemGroupEvents.modifyEntriesEvent(ResourceKey<CreativeModeTab>)` ; ≥26.1 : `CreativeModeTabEvents` | blog https://fabricmc.net/2026/03/14/261.html [V] ; le projet utilise déjà `CreativeModeTabEvents` (3×) → à re-basculer pour J1–J3. |
| Création d'onglet créatif | ≤1.21.11 : `FabricItemGroup.builder()` (Fabric API) ou `CreativeModeTab.builder(...)` ; 26.x : vérifier | NV : état exact dans 26.x non lu | [NV] |
| `displayClientMessage` / `sendSystemMessage` | **non daté** | `Player#displayClientMessage(Component, boolean)` existe toujours (barre d'action) ; `sendSystemMessage(Component)` sur `Player`/`ServerPlayer` existe depuis ≤1.19 | [NV] — aucune rupture trouvée entre 1.21.1 et 26.2 pour ces deux méthodes ; à compiler pour confirmer. |
| `SavedData` / `SavedDataType` | **1.21.5** (probable) | ≤1.21.4 : `new SavedData.Factory<>(ctor, load)` + `dimension.getDataStorage().computeIfAbsent(factory, name)` ; ≥1.21.5 : `SavedDataType<T>` avec `Codec` + `computeIfAbsent(type)` | [NV] (connaissance générale, non confirmée par une source ouverte ici) → le projet utilise `SavedDataType` (3×) ; **J1/J2 nécessitent une implémentation différente**. Point dur n°1. |
| Composants d'objets / codecs | 1.20.5 (existe en J1) ; **1.21.5** : `Codec` pour NBT → SNBT de composants, `Item.Properties` armes/outils/armure en composants | primer 1.21.5 (https://docs.neoforged.net/primer/docs/1.21.5) [V pour armes/outils/armure ; le reste NV] |
| Réseau `PayloadTypeRegistry` / `StreamCodec` | stable depuis 1.20.5/1.21 (`CustomPacketPayload`, `playS2C/C2S().register`) | `FriendlyByteBuf`: `readResourceLocation→readIdentifier` en 1.21.11 | primer 1.21.11 [V partiel : renommage FriendlyByteBuf] ; reste NV. |
| `ServerLivingEntityEvents` | existe depuis Fabric API ~0.9x pour 1.20+ (`ALLOW_DEATH`, `AFTER_DEATH`) | NV : vérifier qu'aucun renommage Fabric API n'a lieu en 26.x | blog 26.1 ne le liste pas dans les renommages [V partiel] |
| GameTest | 26.x : `fabricApi.configureTests{}` (utilisé aujourd'hui) | ≤1.21.11 : `createSourceSet`/`enableGameTests` existent aussi dans les Loom 1.7+ [NV] ; l'API de test Minecraft elle-même a changé en 1.21.5+ (`GameTestHelper`, test environments en registre) [NV] | **Recommandation : désactiver les GameTests sur J1–J3** (sourceSet exclu) et les garder sur J4–J6. |
| Fabric API 26.1 | 26.1 | `fabric` mod ID supprimé → dépendre de `fabric-api` (OK, `fabric.mod.json` du projet le fait) ; `HudRenderCallback→HudElementRegistry` ; `ColorProviderRegistry→BlockColorRegistry` ; modules `fabric-convention-tags-v1` et `fabric-loot-api-v2` supprimés | blog 26.1 [V]. **Attention `fabric-loot-api-v2` supprimé** : si Soulgrave injecte des tables (`loot_table/inject/*.json` : master_key_rare, soul_fragments) via `LootTableEvents`, c'est à migrer en J4+ [V que le module est retiré ; usage exact dans Soulgrave NV]. |
| `GuiGraphics → GuiGraphicsExtractor` | 26.1 | rendu GUI | https://neoforged.net/news/26.1release/ [V] (concerne le client Soulgrave si HUD) |
| Mixins `compatibilityLevel` | JAVA_21 pour J1–J3, JAVA_25 pour J4–J6 | — | `soulgrave.mixins.json` à templater. |
| `fabric.mod.json` | `"minecraft"`, `"java"` à adapter par version (`~1.21.1`, `>=1.21.4 <1.21.5`… ; `">=26.1 <26.2"`), `fabricloader >=0.16` pour 1.21.x | — | utiliser `expand` dans `processResources` (déjà en place). |

Points durs classés : (1) SavedData (API entièrement différente), (2) JSON recettes + `items/` + `setId` (données/assets par version), (3) `Identifier`/`ResourceLocation` + `critereon`, (4) Mixin `dropAllDeathLoot` (2 signatures), (5) plugin Loom remap vs non-remap + Java 21/25, (6) GameTests, (7) `fabric-loot-api-v2` retiré.

## 4. Configuration Stonecutter recommandée

**Version du plugin** : `dev.kikugie.stonecutter` — les sources trouvées parlent de la ligne **0.7 → 0.9+** (Stonecraft 1.14 vise `0.9+`, https://stonecraft.meza.gg/docs/Quickstart) ; la dernière exacte n'a **pas pu être lue** [NV]. Utiliser `version "0.9+"` (ou `0.9.+`) puis fixer sur la version que Gradle résout. Le projet Stonecutter est maintenant hébergé sur Codeberg (le dépôt GitHub est un miroir) ; la doc est sur https://stonecutter.kikugie.dev (page illisible depuis le sandbox → **syntaxe ci-dessous = connaissance générale, [NV], à confirmer sur la doc**). Dépôt de plugin à ajouter : `maven("https://maven.kikugie.dev/releases")`.

**Groovy ou Kotlin ?** Stonecutter n'impose pas Kotlin pour les scripts de build des versions (les exemples publics utilisent `.kts` et `kotlinController = true`, mais le plugin accepte Groovy via `stonecutter.gradle` / `build.gradle` [NV, à tester]). Recommandation prudente : **rester en Groovy** pour `build.gradle` ; si la moindre incompatibilité apparaît avec le « controller » Groovy, migrer uniquement `settings.gradle` + `stonecutter.gradle` en `.kts` (les exemples de la communauté sont en Kotlin, donc plus faciles à copier). Une migration complète en Kotlin DSL n'est **pas** nécessaire a priori [NV].

### settings.gradle (Groovy) [NV – à valider]
```groovy
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven { url = 'https://maven.fabricmc.net/' }
        maven { url = 'https://maven.kikugie.dev/releases' }
    }
}
plugins { id 'dev.kikugie.stonecutter' version '0.9+' }

stonecutter {
    create(rootProject) {
        versions '1.21.1', '1.21.4', '1.21.11', '26.1.2', '26.2', '26.3'
        vcsVersion = '26.3'     // version « active » pour l'IDE
    }
}
rootProject.name = 'soulgrave'
```
(dans 0.7+ `vers(...)` est déprécié au profit de `version(name, mc)` / `versions(...)` [V via Stonecraft migration guide]).

### stonecutter.gradle (racine)
```groovy
plugins { id 'dev.kikugie.stonecutter' }
stonecutter.active '26.3'   // synchronisé avec vcsVersion
```
Les plugins Loom y seront déclarés `apply false` (`id 'net.fabricmc.fabric-loom' ... apply false` et `id 'net.fabricmc.fabric-loom-remap' ... apply false`), puis appliqués conditionnellement dans `build.gradle` (`if (stonecutter.eval(stonecutter.current.version, '>=26.1')) …`).

### versions/<mc>/gradle.properties (exemples)
```
# versions/1.21.1/gradle.properties
minecraft_version=1.21.1
loader_version=0.16.x   # NV : prendre le dernier 0.16/0.17 stable
fabric_api_version=0.116.19+1.21.1
java_version=21
# versions/26.3/gradle.properties
minecraft_version=26.3
loader_version=0.19.5
fabric_api_version=0.170.0+26.3
java_version=25
```
Le `gradle.properties` racine garde `loom_version` par plugin (1.17 pour 26.x ; 1.11–1.15 pour remap [NV]).

### build.gradle
Un seul fichier partagé : choisir plugin Loom, `mappings`, `modImplementation` vs `implementation`, `remapJar` vs `jar`, `options.release`, `JavaVersion` selon `stonecutter.current.parsed >= "26.1"`. Les sources vont dans `src/` unique, les surcharges dans `versions/<mc>/src/main/{java,resources}` (Stonecutter ≥0.4 supporte les dossiers de version [NV]) — **idéal pour les JSON de recettes/items/loot** : mettre `data/soulgrave/recipe/*.json` ancien format dans `versions/1.21.1/src/main/resources/…`.

### Conditions dans le code (syntaxe Stonecutter) [NV]
```java
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

//? if >=1.21.2
properties = properties.setId(ResourceKey.create(Registries.ITEM, id));
```
Pour le swap de type utiliser `//? if >=1.21.11` ou un « swap » `Identifier`/`ResourceLocation` dans la config ; pour SavedData : deux classes (`SavedDataLegacy` / `SavedDataType`) sélectionnées par condition. Les fichiers JSON : Stonecutter peut traiter les `.json` mais les commentaires JSON ne sont pas du JSON valide → **préférer les dossiers par version** pour recettes / `items/` / `loot_table` plutôt que des conditions inline [NV].

## 5. Ordre de travail conseillé
1. Brancher Stonecutter avec **26.2 → 26.3** (même plugin Loom, Java 25) : valide la mécanique sans casser le build actuel.
2. J4 26.1.2 (même plugin, API quasi identique) ; 3. J3 1.21.11 (passage au plugin `-remap`, Java 21, `Identifier` ok) ; 4. J2 1.21.4 (SavedData, composants, `critereon`, tables de données) ; 5. J1 1.21.1 (`setId`, recettes, `items/`, `dropAllDeathLoot`).
6. Pour chaque jalon : compiler + `./gradlew build` ; GameTests seulement J4–J6. CI GitHub : matrice `./gradlew :<mc>:build` (l'auteur déploie via GitHub Actions, donc Java 21 ET 25 dans le workflow, Gradle JVM = 25).

## 6. Sources
- Liste des versions : https://meta.fabricmc.net/v2/versions/game (via WebFetch, 2026-12-22)
- Blog Fabric 26.1 : https://fabricmc.net/2026/03/14/261.html ; 26.3 : https://fabricmc.net/2026/09/15/263.html ; 26.4 : https://fabricmc.net/2026/12/08/264.html ; 1.21.2 : https://fabricmc.net/2024/10/14/1212.html
- Loom (ids de plugin) : https://docs.fabricmc.net/develop/loom/ ; porting : https://docs.fabricmc.net/develop/porting/
- Primers NeoForge (changements vanilla) : https://docs.neoforged.net/primer/docs/ (1.21, 1.21.2, 1.21.4, 1.21.5, 1.21.11, 26.1)
- Stonecraft/Stonecutter versions : https://stonecraft.meza.gg/docs/Quickstart
