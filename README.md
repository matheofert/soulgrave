# Soulgrave

Mod Fabric pour **Minecraft 26.2** (Java 25, mappings Mojang) ; build multi-version (1.21.1 → 26.3), voir [Versions Minecraft prises en charge](#versions-minecraft-prises-en-charge). À la mort d'un joueur, une **tombe** garde ses objets et son expérience au lieu de les éparpiller au sol. Elle est protégée un temps, récupérable avec un clic droit, et peut s'ouvrir avec des clés.

> ⚠️ **État du projet : jamais compilé.** Le code a été écrit sans accès Maven. Avant tout, suivre [`docs/CHECKLIST_COMPILATION.md`](docs/CHECKLIST_COMPILATION.md).

- modid : `soulgrave` — package racine : `fr.matheo.soulgrave`
- Dépendances (`fabric.mod.json`) : `fabricloader >=0.19.0`, `minecraft ~26.2`, `java >=25`, `fabric-api *`
- Environnement : `*` (client et serveur)

---

## Principe de fonctionnement

### Mort → tombe
1. Un unique mixin (`LivingEntityDeathLootMixin`) appelle `DeathHandler` au début de `LivingEntity#dropAllDeathLoot` pour un `ServerPlayer`.
2. L'inventaire est photographié, la tombe est posée et remplie, **et seulement ensuite** l'inventaire du joueur est vidé. Si le placement échoue, rien n'est vidé et Minecraft dépose les objets au sol (message au joueur).
3. L'emplacement est cherché autour du point de mort (rayon `min(16, searchRadiusBase + safetyRadius du niveau)`), puis plus loin de façon clairsemée, puis sur la plateforme de l'End, puis près du lit/ancre de réapparition, puis au spawn du monde. Un message indique si la tombe est « de repli ».
4. Pas de tombe vide : si rien n'est à enterrer, aucune tombe n'est créée.
5. Les objets avec la Malédiction de disparition vanilla restent en place (Minecraft les détruit comme d'habitude).
6. Le point de mort est enregistré (`DeathPointsData`, 5 par joueur par défaut) et le compteur de morts est incrémenté.

### Récupération
- **Clic droit** sur la tombe : récupération, après contrôle d'accès côté serveur.
- **Propriétaire** : retrouve les objets à leur emplacement d'origine si libre. Un autre joueur ne récupère pas les emplacements (pas d'équipement automatique) ; le propriétaire connecté est prévenu du pillage.
- Ce qui ne rentre pas tombe au sol (durée de vie des objets prolongée à 10 min). Jamais de perte, jamais de duplication : le contenu est « pris » une seule fois (`claim()`).
- **Accroupi + clic droit** : aperçu du contenu, soumis au même contrôle d'accès. Il s'affiche dans le chat (résumé groupé par objet, top 10).

### Protection
- Durée = valeur du niveau de la tombe (table `soulgrave_levels.json`) mise à l'échelle par `protectionMinutes / 30` (30 = référence). `protectionEnabled=false` ou `protectionMinutes=0` : aucune protection.
- Comptée en ticks de jeu serveur : elle n'avance que lorsque le serveur tourne.
- Pendant la protection, seuls ouvrent : le propriétaire, une clé valide, ou la clé spéciale (si activée).
- Enchantement `unguarded_grave` sur une pièce d'armure portée : tombe sans protection.

### Expiration
- `expirationMinutes = 0` : la tombe n'expire jamais. Sinon, à l'expiration le contenu est déposé au sol (l'XP en orbes), le bloc est retiré et le propriétaire est prévenu s'il est connecté.
- Pas de tick par tombe : un tick programmé par le monde. Une tombe dans un chunk déchargé expire à son prochain chargement.

### Niveaux (1 à 5)
- Le niveau dépend de la règle `levelRule` : `SURVIVED_DEATHS`, `PLAYER_XP` ou `PLAY_TIME`. C'est le plus haut niveau dont le seuil est atteint (seuils forcés croissants).
- Chaque niveau fixe : durée de protection, rayon de sécurité, % d'XP conservé, emplacements pour objets de mods (`modSlots`), particule. Voir [Configuration](#configuration).
- Le niveau est calculé à la mort, avant l'incrément du compteur de morts ; un message annonce le niveau suivant s'il est atteint.
- Le niveau détermine l'état du bloc (`level` 1..5), donc sa texture, sa lumière (`2 + niveau`) et la fréquence des particules.

### Clés
| Objet | Rôle |
|---|---|
| `grave_key` (clé de tombe) | Clic droit dans le vide : liée à son propriétaire (ouvre toutes ses tombes). Clic droit sur **sa propre** tombe : gravée pour cette tombe précise (prime ensuite). Une clé d'un autre joueur ne peut pas être regravée. Fonctionne pendant la protection. |
| `master_key` (clé spéciale) | Ouvre la tombe protégée de n'importe qui. Soumise à `masterKeyEnabled`, au cooldown `masterKeyCooldownSeconds` et au journal `masterKeyAuditLog`. Pas de recette : butin (3 % dans `simple_dungeon`, `bastion_treasure`, `ancient_city`) ou commande `/give`. Absente des onglets créatifs. |
| `soul_fragment` | Ingrédient (recettes ci-dessous ; butin dans `simple_dungeon`, `bastion_other`, `ancient_city`). |

Recettes (fichiers `data/soulgrave/recipe/`) :
- `soul_fragment` : 2 sable des âmes + 1 éclat d'améthyste (sans forme) → 2 fragments.
- `death_compass` : 4 fragments en croix autour d'une boussole.
- `recall_tablet` : 6 pierres taillées (haut et bas), fragment / perle de l'Ender / fragment au milieu.
- `grave_key` : lingot d'or (G), fragment d'âme (F), 2 lingots de fer (I), motif `GF` / `I` / `I` — **forme invalide à corriger**, voir [Limites connues](#limites-connues).

### Enchantements (data-driven, comportement en Java)
| Id | Niveaux | Effet |
|---|---|---|
| `soul_bond` | 1..4 | L'objet revient au joueur à la réapparition. Durabilité conservée avec probabilité 25 / 50 / 75 / 100 % ; sinon usure de 25 % du maximum, sans casser l'objet. Applicable aux objets du tag `soulgrave:soul_bond_items`. |
| `curse_of_death` | 1 | Annule le Lien d'âme : l'objet va toujours dans la tombe. Exclusif avec `soul_bond`. |
| `soul_siphon` | 1..3 | Sur l'armure : +10 points de % d'XP par niveau cumulé (max +30), rendus à la réapparition. Tombe + siphon ne dépassent jamais 100 %. |
| `shadow_step` | 1..3 | À la réapparition : invisibilité 100 ticks × niveau et vitesse (niveau − 1) pendant 200 ticks. Prend le niveau le plus haut parmi les pièces d'armure. |
| `unguarded_grave` | 1 | Une pièce équipée avec : tombe sans protection. |
| `grave_pull` | 1..3 | **Données seulement** : aucun effet en v1. |

### Boussole de mort et tablette de rappel
- **`death_compass`** : le serveur met à jour chaque seconde le composant `lodestone_tracker` vers la dernière tombe non récupérée (sans bloc de magnétite). Clic droit : affiche les coordonnées. Dans une autre dimension, l'aiguille tourne (comportement vanilla).
- **`recall_tablet`** : téléporte près de la dernière tombe non récupérée. Contrôles faits **avant** la téléportation (cooldown, niveaux d'XP, tombe existante, dimension chargée, point d'arrivée sûr) ; coûts (niveaux d'XP, tablette consommée, cooldown) appliqués **seulement après succès**. En créatif : gratuit. Le cooldown est en mémoire (remis à zéro au redémarrage).

### Réapparition
Les objets liés (`soul_bond`), l'XP du siphon et l'effet de `shadow_step` sont stockés dans une pièce jointe persistante du joueur (`SoulKeep`), restituée au respawn (`COPY_FROM`, puis `AFTER_RESPAWN`/`JOIN`). Survit à une déconnexion sur l'écran de mort.

---

## Configuration

Deux fichiers dans le dossier `config/` : créés avec les défauts s'ils sont absents. Les valeurs hors bornes sont ramenées dans les bornes ; une valeur invalide donne le défaut avec un avertissement dans le journal ; aucun crash. Un fichier JSON invalide est laissé intact (corriger puis `/tombe admin reload`).

### `config/soulgrave.json`
| Champ | Type | Défaut | Bornes |
|---|---|---|---|
| `version` | int | 1 | écrit par le mod |
| `maxDeathPoints` | int | 5 | 1..50 |
| `protectionEnabled` | bool | true | — |
| `protectionMinutes` | int | 30 | 0..10080 (0 = pas de protection) |
| `expirationMinutes` | int | 0 (jamais) | 0..525600 |
| `respectKeepInventory` | bool | true | — |
| `createGraveWithKeepInventory` | bool | false | — |
| `levelRule` | enum | `SURVIVED_DEATHS` | `SURVIVED_DEATHS`, `PLAYER_XP`, `PLAY_TIME` |
| `masterKeyEnabled` | bool | true | — (aussi : le butin de la clé n'est injecté que si true) |
| `masterKeyCooldownSeconds` | int | 300 | 0..86400 |
| `masterKeyAuditLog` | bool | true | — |
| `recallCooldownSeconds` | int | 600 | 0..86400 |
| `recallXpLevelCost` | int | 5 | 0..100 (niveaux d'XP) |
| `recallSafetyCheck` | bool | true | — |
| `searchRadiusBase` | int | 4 | 1..32 |

Notes : `searchRadiusBase` sert au placement de la tombe (additionné au `safetyRadius` du niveau, plafonné à 16) et à la recherche d'un point d'arrivée de la tablette (plafonnée à 16). Le changement de `masterKeyEnabled` pour le butin est lu au chargement des données (`/reload`).

### `config/soulgrave_levels.json`
Format : `{ "version": 1, "levels": [ {...}, ... ] }`, une entrée par niveau identifiée par `level` (1..5). Entrée ou champ manquant ou invalide : défaut.

| Champ | Bornes | Niv. 1 | Niv. 2 | Niv. 3 | Niv. 4 | Niv. 5 |
|---|---|---|---|---|---|---|
| `protectionMinutes` | 0..10080 | 30 | 45 | 60 | 90 | 120 |
| `safetyRadius` | 1..32 | 4 | 6 | 8 | 10 | 12 |
| `xpKeptPercent` | 0..100 | 40 | 55 | 70 | 85 | 100 |
| `modSlots` | 0..64 | 0 | 2 | 4 | 6 | 9 |
| `particle` | texte | `soulgrave:grave_ambient` (tous) | | | | |
| `requiredDeaths` | 0..1 000 000 | 0 | 3 | 8 | 15 | 30 |
| `requiredXpLevel` | 0..100 000 | 0 | 10 | 20 | 30 | 40 |
| `requiredPlayMinutes` | 0..2 147 483 647 | 0 | 120 | 600 | 1800 | 3600 |

Les seuils du niveau 1 sont forcés à 0, et chaque seuil est relevé au minimum du précédent. `modSlots` = nombre d'objets d'inventaires de mods qui entrent dans la tombe ; le surplus est posé au sol à côté (sans disparition). Une `particle` inconnue ou paramétrée retombe sur la particule vanilla `SOUL`.

`/tombe admin reload` recharge les deux fichiers.

---

## Commandes

Racine : `/tombe`.

| Commande | Niveau d'opérateur | Effet |
|---|---|---|
| `/tombe liste` | aucun (tous) | Liste vos points de mort : dimension, coordonnées, niveau, état (à récupérer / récupérée), distance si même dimension. |
| `/tombe retour` | aucun (tous) | Coordonnées de la dernière tombe non récupérée. |
| `/tombe admin liste <joueur>` | 2 | Points de mort d'un joueur connecté. |
| `/tombe admin niveau <joueur>` | 2 | Niveau de tombe calculé, morts survécues, niveau d'XP, règle active. |
| `/tombe admin reset <joueur>` | 2 | Efface les points de mort du joueur (n'enlève pas les tombes posées). |
| `/tombe admin reload` | 2 | Recharge `soulgrave.json` et `soulgrave_levels.json`. |

---

## Compatibilité

- **keepInventory** : avec la règle active et `respectKeepInventory=true` (défaut), pas de tombe : seuls les effets de réapparition (`shadow_step`) s'appliquent. `createGraveWithKeepInventory=true` force la tombe malgré tout.
- **Casse** : en survie le bloc est incassable et insensible aux explosions, pistons, dragon et wither (tags `dragon_immune`/`wither_immune`, voir la checklist). **Seul un opérateur en créatif peut casser une tombe**, son contenu tombe alors au sol (filet `preRemoveSideEffects`).
- **Hoppers / tuyaux** : la tombe n'est pas un `Container`, rien n'en est extractible.
- **Mods d'inventaire supplémentaire (sacs, bijoux...)** : via `GraveApi`.

```java
GraveApi.register(new ExtraInventoryProvider() {
    @Override public List<ItemStack> collect(ServerPlayer p) { return MonMod.objetsDe(p); } // ne rien modifier ici
    @Override public void clear(ServerPlayer p) { MonMod.vider(p); }                        // appelé une fois, après l'écriture de la tombe
});
```
Un fournisseur qui lève une exception à la collecte est ignoré et **n'est pas vidé** (rien de perdu ni dupliqué) ; une erreur au `clear` est journalisée (duplication possible). Le nombre d'objets de mods acceptés dépend de `modSlots` ; l'excédent est posé au sol.

### Serveur dédié — client sans le mod
⛔ **Un client sans Soulgrave ne peut pas rejoindre un serveur qui l'a installé** : le bloc, le type de bloc-entité, les objets, le composant `key_binding` et les payloads réseau sont dans les registres synchronisés. Les joueurs doivent installer le mod (et Fabric API) avec la même version.

---

## Structure du projet

```
build.gradle.kts, settings.gradle.kts, stonecutter.gradle.kts, gradle.properties   (Stonecutter ; ancien build Groovy mono-version : legacy-build/, ignoré par Gradle)
versions/<mc>/src/main/resources/     surcharges de ressources par version (1.21.1, 1.21.4)
ARCHITECTURE.md                       contrat entre lots
docs/API_A_VERIFIER.md                API incertaines par lot
docs/CHECKLIST_COMPILATION.md         liste triée par risque
src/main/java/fr/matheo/soulgrave/
  Soulgrave, SoulgraveClient, ModRegistries
  mixin/      LivingEntityDeathLootMixin (seul mixin)
  block/      GraveBlock, GraveBlockEntity, GraveInteractions, GraveLevelProperty
  death/      DeathHandler, GravePlacer, PlacementRules, GraveRecovery, GraveRules, SoulKeep, GraveContents, GraveApi, ExtraInventoryProvider, AdvancementHelper
  death/data/ DeathPointsData, DeathPoint
  config/     SoulgraveConfig, GraveLevels, LevelStats, ConfigLoader
  command/    ModCommands
  item/       GraveKeyItem, MasterKeyItem, DeathCompassItem, RecallTabletItem, SoulFragmentItem, KeyAccess, KeyBinding, MasterKeyAudit, PlayerCooldowns, RecallSafety, ItemRegistrar, ItemConfig
  network/    ModNetwork, GraveListPayload, GraveListRequestPayload, GravePreviewPayload, client/ClientReceivers
src/main/resources/
  fabric.mod.json, soulgrave.mixins.json
  assets/soulgrave/   blockstates, models, items, particles, lang (en_us, fr_fr), README_ASSETS.md
  data/soulgrave/     recipe, loot_table, enchantment, advancement, tags
  data/minecraft/tags/ (enchantment, block)
src/test/java/        PlacementRulesTest, GraveRulesTest, SoulgraveConfigTest, GraveLevelsTest
```
La logique « pure » (règles, placement, config, cooldowns, recherche de point sûr) n'a aucune dépendance Minecraft pour être testable.

---

## Assets provisoires à remplacer

Textures, modèles de blocs et d'objets, particule : tous provisoires et remplaçables sans toucher au code. Détail et mode d'emploi : [`src/main/resources/assets/soulgrave/README_ASSETS.md`](src/main/resources/assets/soulgrave/README_ASSETS.md). Aucun son personnalisé (sons vanilla).

---

## Versions Minecraft prises en charge

Un seul code source (Stonecutter), un `.jar` par jalon : `soulgrave-1.0.0+<mc>.jar`. Détails : [`docs/MULTIVERSION.md`](docs/MULTIVERSION.md), [`docs/MULTIVERSION_PLAN.md`](docs/MULTIVERSION_PLAN.md).

| Jalon | Couvre (d'après le plan) | Java |
|---|---|---|
| **26.3** | 26.3 ; 26.4/26.4.1 à tester avec ce jar | 25 |
| **26.2** (référence) | 26.2 | 25 |
| **26.1.2** | 26.1 – 26.1.2 | 25 |
| **1.21.11** | 1.21.5 – 1.21.11 | 21 |
| **1.21.4** | 1.21.4 (1.21.2–1.21.3 : assets différents, non visés) | 21 |
| **1.21.1** | 1.21 – 1.21.1 | 21 |

⚠️ Les versions **intermédiaires** (couvertes par un jalon mais non citées : 26.1, 26.1.1, 1.21.5 à 1.21.10, etc.) **n'ont pas été vérifiées** : elles sont supposées compatibles avec le jar du jalon, rien de plus.

**État** : seule la **26.2** est validée par la CI et les GameTests. Les autres nœuds sont écrits sans compilation et sont **à valider un par un** (en CI, ils sont en `continue-on-error`).

```bash
./gradlew build -Psoulgrave.nodes=<version|all>   # ex. 1.21.4, 26.3,1.21.1 ou all ; 26.2 est toujours chargée
```
Jars : `versions/<mc>/build/libs/`.

> ⚠️ **Mise à jour d'un monde entre versions** (surtout de 1.21.1/1.21.4 vers une version plus récente) : Minecraft ne convertit **pas** les objets rangés dans les tombes ; un objet dont le format a changé peut devenir illisible et être perdu. **Récupérez vos tombes avant de changer de version.** Le suivi des points de mort (`/tombe liste`, boussole, compteur de morts) repart aussi de zéro entre 1.21.x et 26.x.
>
> ⚠️ **Pas de GameTest sur 1.21.x** (1.21.1, 1.21.4, 1.21.11) : le comportement à la mort n'y est testé qu'à la main.

---

## Build

```bash
gradle wrapper --gradle-version 9.8.2   # le wrapper n'est pas fourni (la CI le génère)
./gradlew build                         # nœud 26.2 : compile, tests unitaires, GameTests
./gradlew :26.2:runGameTest             # GameTests seuls (nœuds 26.x)
./gradlew :1.21.4:build -Psoulgrave.nodes=1.21.4   # un autre nœud
```
- Versions (Loom, Loader, Fabric API par nœud) : `gradle.properties` et table `NODES` de `build.gradle.kts`, à confirmer sur https://fabricmc.net/develop.
- Gametest : `src/gametest` (mod id `soulgrave-gametest`), créé par `fabricApi.configureTests` sur les nœuds 26.x seulement. Nom exact de la tâche à confirmer en CI.
- Tests unitaires présents : `PlacementRulesTest`, `GraveRulesTest`, `SoulgraveConfigTest`, `GraveLevelsTest`. Il n'y a pas de test pour les classes `item/` (cooldowns, clés, sécurité de la tablette).

---

## Licence

**Provisoire : `All-Rights-Reserved`** (valeur de `fabric.mod.json`). À choisir par l'auteur avant toute publication.

---

## Décisions d'architecture prises

- **Un seul mixin, sur `LivingEntity#dropAllDeathLoot` (début de méthode).** Aucun événement Fabric ne tombe au bon moment : `ALLOW_DEATH` est appelé avant le totem d'immortalité et peut être annulé par un autre mod (on viderait l'inventaire d'un joueur qui ne meurt pas), `AFTER_DEATH` arrive à la fin de `ServerPlayer.die`, quand l'inventaire est déjà éparpillé. Le début de `dropAllDeathLoot` est entre les deux : mort certaine, rien de déposé. Priorité 500 pour passer avant les mods qui déposent leur propre inventaire au même endroit. Alternative notée : `Player#dropEquipment`.
- **Écrire d'abord, vider ensuite.** Tombe écrite (BlockEntity + `setChanged`) avant de vider le joueur ; échec de placement ⇒ rien n'est vidé, comportement vanilla.
- **`soul_bond` = restitution au respawn**, pas conservation magique : les objets sont retirés à la mort, stockés dans `SoulKeep` (persistant), puis rendus via `COPY_FROM` ; ce qui ne rentre pas est posé au sol au respawn. `curse_of_death` l'emporte toujours.
- **Seul un opérateur en créatif casse une tombe** (`PlayerBlockBreakEvents.BEFORE`) ; en survie le bloc est incassable et résistant aux explosions. Dans tous les cas le contenu est déposé au sol si le bloc disparaît (`preRemoveSideEffects`).
- **Pas de `Container` ni de synchronisation du contenu au client** : le contenu ne passe que par l'aperçu, après contrôle d'accès serveur.
- **Butin de la clé spéciale par `LootTableEvents.MODIFY`** (Fabric API) : vanilla n'offre aucun mécanisme purement data pour injecter dans des tables existantes. N'injecte que dans les tables d'origine (pas celles remplacées par un datapack) ; la clé spéciale respecte `masterKeyEnabled`.
- **Écran de liste et aperçu en chat en v1** : pas d'écran personnalisé ; l'aperçu est un résumé dans le chat, la liste passe par `/tombe liste`.
- **Anti-duplication** : `claim()` à usage unique avant tout don ; surplus au sol ; fournisseurs d'inventaires de mods isolés (erreur ⇒ ignoré, non vidé).
- **Pas de tick par tombe** : expiration par tick programmé du monde, vérifiée aussi à l'interaction.
- **Données versionnées** (`dataVersion`/`version` dans la tombe, `SoulKeep`, `DeathPointsData`, fichiers de config) ; config invalide ⇒ défauts + avertissement, jamais de crash.
- **Compat réseau** : tout est décidé côté serveur ; le client ne fait qu'afficher.
- **Succès (advancements)** `first_grave`, `recovered`, `engraved_key` accordés par Java (`AdvancementHelper`), car leur critère est `minecraft:impossible`.
- **Tablette** : tout est vérifié avant la téléportation, coûts appliqués après succès seulement.
- **Boussole** : réutilise `lodestone_tracker` vanilla, pas de code client.

---

## Limites connues

- **Aucune touche ni écran pour la liste** : `ClientReceivers.requestList()` n'est appelé nulle part (les clés `key.soulgrave.open_list` et `gui.soulgrave.*` sont inutilisées). Utiliser `/tombe liste`.
- **Arrêt brutal du serveur** : le chunk de la tombe et le fichier du joueur ne sont pas écrits au même instant ; selon la dernière sauvegarde, on peut retrouver un état antérieur (perte ou doublon). Minecraft n'offre pas de transaction commune.
- **Jamais compilé ni lancé** : toutes les API listées dans `docs/CHECKLIST_COMPILATION.md` sont des hypothèses.
- **Recette `grave_key`** : le motif `["GF","I","I"]` a des lignes de longueurs différentes ; le format de recette vanilla exige des lignes de même largeur. À corriger (par ex. `"GF"`, `"I "`, `"I "`) avant le premier lancement. Constat de lecture, hors `API_A_VERIFIER.md`.
- **`grave_pull`** : données seulement, sans effet.
- **Cooldowns** (tablette, clé spéciale) en mémoire : remis à zéro à chaque redémarrage.
- **`GraveBlockEntity`** : un format de sauvegarde unique existe pour l'instant (pas de migration).
- **Tags `minecraft:dragon_immune` / `wither_immune`** : s'ils n'existent plus en 26.2, ils sont sans effet ; l'indestructibilité en survie repose alors sur la dureté du bloc.
- **Langue** : `soulgrave.command.list.none` et `.list.header` reçoivent un argument de plus que le texte n'en utilise (inoffensif) ; clés `command.soulgrave.*` historiques conservées en doublon.
- **Assets** : `items/death_compass.json` (range_dispatch sur `minecraft:compass`) et le fond de l'advancement `root` sont à vérifier contre le jeu cible.
- **Messages et textes** : certaines clés de langue ne sont référencées que par les JSON (advancements, enchantements).
- **Pas de tests** pour `item/` ni de GameTests (`src/gametest` absent).
- **Les rapports de lots** autres que `docs/API_A_VERIFIER.md` ne sont pas présents dans `docs/` ; les décisions ci-dessus viennent d'`ARCHITECTURE.md` et du code.
