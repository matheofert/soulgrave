# Soulgrave multi-version (1.21.1 → 26.3)

Un seul code source (`src/`), un `.jar` par jalon Minecraft. Outils de **compilation** uniquement (rien n'est embarqué, les joueurs n'installent que Fabric API) :
[Stonecutter](https://plugins.gradle.org/plugin/dev.kikugie.stonecutter) 0.10.1 (préprocesseur de versions) et
loom-back-compat 0.3 (`dev.kikugie.loom-back-compat` : choisit Loom « non obfusqué » en 26.x, Loom « remap » en 1.21.x). Même configuration que Kaldrith (`/home/claude/kaldrith`, référence qui compile). Plan détaillé : `docs/MULTIVERSION_PLAN.md`.

> **État** : configuration écrite sans pouvoir compiler (relue deux fois) ; **à valider en CI**. Seul **26.2** est « prêt » (chargé par défaut). Doutes : `docs/API_A_VERIFIER.md`, section « Multi-version : build ».

## Jalons (fichiers publiés)

| Nœud | `fabric.mod.json` (minecraft) | Fabric API | Java | Plugin Loom (auto) | GameTest | CI |
|---|---|---|---|---|---|---|
| 26.3 | `~26.3` | 0.170.0+26.3 | 25 | fabric-loom | oui | continue-on-error |
| **26.2** (référence) | `~26.2` | 0.155.2+26.2 | 25 | fabric-loom | oui | **bloquant** |
| 26.1.2 | `>=26.1 <26.2` | 0.155.4+26.1.2 | 25 | fabric-loom | oui | continue-on-error |
| 1.21.11 | `~1.21.11` | 0.141.7+1.21.11 | 21 | fabric-loom-remap | **non** | continue-on-error |
| 1.21.4 | `~1.21.4` | 0.119.4+1.21.4 | 21 | fabric-loom-remap | **non** | continue-on-error |
| 1.21.1 | `>=1.21 <=1.21.1` | 0.116.19+1.21.1 | 21 | fabric-loom-remap | **non** | continue-on-error |

Les valeurs sont dans `build.gradle.kts` (table `NODES`). Fabric Loader de développement : 0.20.1 (`gradle.properties`) ; minimum déclaré dans `fabric.mod.json` : 0.19.5 (26.3), 0.19.0 (26.x), 0.16.0 (1.21.x). Loom : `loomx.loom_version=1.19-SNAPSHOT` (fournit les deux variantes). Gradle : **9.8.2** (≥ 9.6.0 exigé par 26.3 ; même version que Kaldrith). Le wrapper n'est pas versionné : la CI le génère (`gradle wrapper --gradle-version 9.8.2`) ; en local : `gradle wrapper --gradle-version 9.8.2`.

Version du jar : `<mod_version>+<mc>` (ex. `soulgrave-1.0.0+26.2.jar`) ; c'est aussi le champ `version` de `fabric.mod.json`. Jars : `versions/<mc>/build/libs/`.

## Sélection des nœuds

- Défaut : `readyNodes` = `26.2` seul (`settings.gradle.kts`).
- `-Psoulgrave.nodes=1.21.4` : 26.2 + ce nœud. `-Psoulgrave.nodes=26.3,1.21.1` : une liste. `-Psoulgrave.nodes=all` : tous.
- 26.2 est toujours chargée (version de référence / `vcsVersion`). Chaque nœud se compile à part : un nœud cassé ne bloque pas les autres (la CI fait un job par nœud).
- Valider un nœud = l'ajouter à `readyNodes` (settings) et passer `experimental: false` dans `.github/workflows/build.yml`.

## Commandes

- `./gradlew :26.2:build` : compile + `test` (JUnit) + `runGameTest` (26.x) ; sur la CI : `-Psoulgrave.nodes=<mc>` en plus.
- `./gradlew :1.21.4:build -Psoulgrave.nodes=1.21.4` : un autre nœud.
- `./gradlew :26.2:runGameTest` · `:26.2:runClient` (monde dans `run/26.2/`) · `collectJar` (copie les jars dans `build/libs/`).
- Version affichée dans `src/` : tâches « Set active project to … » (groupe stonecutter).
- Ancien build mono-version 26.2 : `legacy-build/` (copier `settings.gradle`, `build.gradle`, `gradle.properties` à la racine et supprimer les `.kts`).

## Ressources par version (pour les agents données)

- **Base** : `src/main/resources` (format 26.2, vaut par défaut pour 26.3, 26.2, 26.1.2 et 1.21.11 sans overlay).
- **Overlay d'un nœud** : `versions/<mc>/src/main/resources/` — **chemin exact**, mêmes sous-dossiers que la base (`data/soulgrave/recipe/x.json`, `assets/soulgrave/...`). Ajouté au sourceSet `main` seulement si le dossier existe à la configuration.
- **Remplacement** : un fichier de même chemin que dans la base REMPLACE celui de la base (le build écarte la copie de la base dans `processResources`, résultat indépendant de l'ordre).
- **Suppressions** (un overlay ne sait pas supprimer) : `build.gradle.kts`, `baseExcludePrefixes` — pour les nœuds `<1.21.4` (donc 1.21.1), `assets/soulgrave/items/` n'est pas embarqué. Pour exclure autre chose, ajouter un préfixe dans cette liste (n'écarte que la **base**, un overlay au même chemin reste).
- **Filtrage** : `fabric.mod.json` et `*.mixins.json` passent par `expand` avec les propriétés du nœud : `${version}`, `${minecraft}` (plage), `${java}` (« 21 »/« 25 »), `${loader}` (Loader minimal). `soulgrave.mixins.json` : `"JAVA_25"` est remplacé par `"JAVA_<java>"` du nœud (ou écrire `"JAVA_${java}"`). Le `fabric.mod.json` de `src/gametest/resources` voit son champ `minecraft` aligné sur le nœud. **Ne pas** mettre de `${...}` dans d'autres JSON (non filtrés).

## Écrire du code pour plusieurs versions

Commentaires Stonecutter dans le Java (`//? if >=1.21.2 { … //?} else { /* … *///?}`), les surcharges de **code** sont dans `src/`, pas dans `versions/`. Renommages automatiques déjà appliqués aux sources générées (`sourceRewrites` dans `build.gradle.kts`, idempotents, sans effet si le code a déjà ses propres `//? if`) :
- avant 26.1 : `PayloadTypeRegistry.serverboundPlay()/clientboundPlay()` → `playC2S()/playS2C()` ;
- avant 1.21.11 : `Identifier` → `ResourceLocation`, `IdentifierException` → `ResourceLocationException`, `.identifier()` → `.location()`, `advancements.criterion` → `critereon`.

Aucune dépendance de compilation supplémentaire : `org.jetbrains:annotations` n'est plus utilisé par `src/` (retirée du build).

## CI (`.github/workflows/build.yml`)

Matrice : un job par nœud, `fail-fast: false`, 26.2 bloquant, les autres `continue-on-error`. JDK 21 (nœuds 1.21.x, installé en premier) puis JDK 25 (JAVA_HOME par défaut : Gradle tourne toujours en 25 car le nœud 26.2 est chargé dans chaque build). Gradle via `gradle/actions/setup-gradle`, wrapper généré si absent, artefacts `soulgrave-jar-<mc>` et `logs-<mc>`.
