# Multi-version : code Java

Un seul code source. Les différences de version sont isolées dans `fr.matheo.soulgrave.compat` ; hors de ce paquet, il ne reste que
les conditions `<26.3` de `GraveBlock` (codec de bloc). Syntaxe Stonecutter reprise de Kaldrith (`core/Compat.java`).

**Vérifié / non vérifié.** Aucune compilation avec le vrai jeu n'a eu lieu (dépôts Maven et Mojang inaccessibles). Chaque signature a été
lue dans une source publique **de la version concernée**, puis les 6 variantes générées ont été compilées par `javac` contre des
**ébauches écrites à la main** d'après ces signatures : cela valide la syntaxe, les imports et les types du mod, pas l'exactitude des ébauches.

Sources : **P** = Parchment (signatures, étiquettes 1.21.1, 1.21.4, 1.21.11) ; **N** = patchs/tests NeoForge (1.21.1, 1.21.4, 1.21.11, 26.1.x, 26.2.x, 26.3.x) ;
**Pa** = patchs Paper (1.21.4, 1.21.11, 26.1.2, 26.2, 26.3) ; **F** = sources Fabric API (branches 1.21.1, 1.21.4, 1.21.11, 26.1.2, 26.2, 26.3) ;
**M** = guides de migration NeoForge (`primers/<version>`) ; **S** = connaissance générale, sans source lue. Kaldrith n'a compilé que 26.2 et 26.1.2 :
ses branches 1.21.x ont servi de piste, pas de preuve.

## Classes de compatibilité

| Classe | Rôle |
|---|---|
| `Ids` | identifiants, clés de registre, nom d'une clé, particule par nom |
| `Registrar` | blocs, objets, objet de bloc (`setId`), pistons, onglets créatifs |
| `ModItem` | `use`, `inventoryTick`, `appendHoverText` |
| `StoredBlock` | `useItemOn`, retrait du bloc avant 1.21.5, rendu |
| `StoredBlockEntity`, `DataWriter`, `DataReader` | sauvegarde de la tombe, filet anti-perte au retrait |
| `StoredData` | données du monde (`SavedData`) |
| `Network` | déclaration des paquets |
| `Players` | connexion, messages, droits, réapparition, téléportation, fermeture du menu à la mort, effet de vitesse |
| `Worlds` | hauteurs, keepInventory, spawn, butin imbriqué |
| `client.ClientCompat` | particule, aiguille de la boussole (client seulement) |

## Tableau des API

| API | Bascule | Avant → après | Source | Confiance |
|---|---|---|---|---|
| `LivingEntity#dropAllDeathLoot(ServerLevel, DamageSource)` | aucune | identique de 1.21.1 à 26.3. **Le plan se trompait** (pas de variante sans `ServerLevel` en 1.21.1) : un seul mixin | P, N (6 versions) | haute |
| `ServerPlayer.die` appelle `dropAllDeathLoot` | aucune | idem | Pa (1.21.4 → 26.3) ; 1.21.1 : S | haute / moyenne |
| `ResourceLocation` → `Identifier`, `ResourceKey#location` → `identifier` | 1.21.11 | renommage | P, M, F | haute |
| `Properties#setId`, `useBlockDescriptionPrefix` | 1.21.2 | absent → obligatoire | M, N | haute |
| `Registry#get(id)` → `getValue(id)` | 1.21.2 | renommage | P, M | haute |
| `Item#use` | 1.21.2 | `InteractionResultHolder<ItemStack>` → `InteractionResult` | P, M | haute |
| `BlockBehaviour#useItemOn` | 1.21.2 | `ItemInteractionResult` (`SKIP_DEFAULT…`, `PASS_TO_DEFAULT…`) → `InteractionResult` (`PASS`, `TRY_WITH_EMPTY_HAND`) | P, M, F | haute |
| `getMinBuildHeight/getMaxBuildHeight` → `getMinY/getMaxY` | 1.21.2 | le nouveau maximum vaut un de moins (corrigé dans `Worlds.maxY`) | M | haute |
| `teleportTo(..., Set, yaw, pitch[, boolean])` | 1.21.2 | paramètre ajouté | P, M | haute |
| `AbstractContainerMenu#removed` sur joueur mort | ≤ 1.21.4 | 1.21.1 jette au sol ; 1.21.4 range dans l'inventaire (`dropOrPlaceInInventory`) | P (méthode absente en 1.21.1), Pa ; comportement 1.21.1 : S | moyenne |
| `items/*.json` / `ItemProperties` (« angle ») | 1.21.4 | prédicat déclaré en Java avant | P, F (accès élargi par Fabric API), N | haute |
| `inventoryTick`, `appendHoverText` | 1.21.5 | nouvelles signatures | P, M | haute |
| `onRemove` → `BlockEntity#preRemoveSideEffects` | 1.21.5 | le retrait passe du bloc au BlockEntity | P, M | haute |
| `SavedData.Factory` + `save` → `SavedDataType` | 1.21.5 | conversion NBT manuelle avant | P, M, N, F | haute |
| `DataFixTypes` nul | aucune | rendu valide par Fabric API | F (1.21.1, 1.21.11, 26.x) | haute |
| `ServerPlayerEvents.JOIN` | 1.21.5 | `ServerPlayConnectionEvents.JOIN` avant (absent de la branche 1.21.4) | F | haute |
| `MobEffects.MOVEMENT_SPEED` → `SPEED` | 1.21.5 | renommage | M, N | haute |
| Réapparition du joueur | 1.21.5 puis 1.21.9 | `getRespawnPosition/Dimension` → `RespawnConfig` → `respawnData()` | M, Pa | haute (branche 1.21.5–1.21.8 : moyenne, hors jalons) |
| `serverLevel()` → `level()` | 1.21.6 | type covariant | M, N, Pa | haute |
| `CompoundTag` → `ValueInput/ValueOutput` | 1.21.6 | sauvegarde des BlockEntity | P, M | haute |
| `GameProfile#getName` → `name` | 1.21.9 | record | N, F | haute |
| `getSharedSpawnPos` → `getRespawnData().pos()` | 1.21.9 | spawn du monde | M, N, Pa | haute |
| `GameRules` | 1.21.11 | `getBoolean(RULE_KEEPINVENTORY)` → `gamerules.GameRules.get(KEEP_INVENTORY)` | M, Pa | haute |
| Droits d'opérateur | 1.21.11 | `hasPermissions(2)`, `source.hasPermission(2)` → `permissions()`, `Commands.hasPermission(...)` | P, M, N | haute |
| `displayClientMessage` → `sendOverlayMessage` / `sendSystemMessage` | 26.1 | séparé en deux | M, P, N | haute |
| `ItemGroupEvents` → `CreativeModeTabEvents` | 26.1 | renommage Fabric | F | haute |
| `playS2C/playC2S` → `clientboundPlay/serverboundPlay` | 26.1 | renommage Fabric | F | haute |
| `ParticleFactoryRegistry` → `ParticleProviderRegistry` | 26.1 | renommage Fabric | F | haute |
| Id de `SavedDataType` : `String` → `Identifier` | 26.1 | `data/soulgrave_death_points.dat` → `data/soulgrave/death_points.dat` | M, N, F | haute |
| `Block#codec`, `simpleCodec` | 26.3 | supprimés | M, N | haute |
| `PushReaction.BLOCK` → `IMMOVEABLE` | 26.3 | renommage | M (N pour les valeurs voisines) | haute |
| `NestedLootTable.lootTableReference(ResourceKey)` → `(Holder)` | 26.3 | la table est cherchée dans `registries` | F (test Fabric 26.3), N, M | haute |
| `FACING` (`DirectionProperty` en 1.21.1, `EnumProperty<Direction>` ensuite) | 1.21.2 | aucune condition : déclaré en `EnumProperty<Direction>` | M | haute |
| `BaseEntityBlock#getRenderShape` | 1.21.1 et peut-être 1.21.4 | invisible par défaut : redéfini en `MODEL` avant 26.1 | P (redéfinition présente) ; valeur `INVISIBLE` : S | moyenne |

Sans changement constaté : `LootTableEvents.MODIFY` (v3), attachements Fabric (persistants, avec registres), `COPY_FROM`, `AFTER_RESPAWN`, `UseBlockCallback`,
`PlayerBlockBreakEvents`, `FabricBlockEntityTypeBuilder`, `EnchantmentHelper.has/getItemEnchantmentLevel`, `ExperienceOrb.award`, `Inventory`, `doCloseContainer`.

## Pas de perte d'objet, version par version

- **Ordre de la mort** : inchangé et commun (photographier, écrire la tombe, puis vider le joueur).
- **Retrait du bloc** (casse, commande, autre mod) : `preRemoveSideEffects` depuis 1.21.5, `StoredBlock#onRemove` avant. Même filet : le contenu tombe au sol.
- **Curseur et grille de craft, 1.21.1** : `Players.closeMenu` présente le joueur vivant (vie à 1, puis remise à sa valeur dans un `finally`) le temps
  de fermer le menu, pour que ces objets aillent dans la tombe. Sans cela ils tombent au sol comme en vanilla.
- **Lecture d'une tombe** : objet par objet partout ; un objet illisible est journalisé en erreur et ignoré, les autres sont gardés.
- **Mise à jour d'un monde (non couvert)** : Minecraft ne convertit pas les objets rangés dans une tombe ou dans la réserve d'âme. Si le format des
  composants change entre deux versions (cas de 1.21.5 d'après S), un objet concerné peut devenir illisible et être perdu.
  **Récupérer les tombes avant de passer un monde de 1.21.1/1.21.4 à une version plus récente.** À écrire dans le README.
  Le suivi (`/tombe liste`, boussole, compteur de morts) repart aussi de zéro entre 1.21.x et 26.x : le fichier change de nom.

## Fonctions dégradées

- Aucune fonction du mod n'est désactivée sur un jalon.
- 1.21.1 et 1.21.4 : le rattrapage de la réserve d'âme à la connexion se fait un peu plus tôt (avant l'ajout du joueur au monde).
- GameTests : absents de 1.21.1, 1.21.4 et 1.21.11 (sourceset non créé). La mort n'y est donc testée par **aucun** test automatique.

## Points à surveiller à la première compilation

1. **26.3** : `registries.getOrThrow(...)` dans l'événement de butin ; disparition des codecs de blocs.
2. **26.1.2** : rien de propre à cette version ; `makeMockServerPlayerInLevel` des GameTests supposé présent (non lu), comme en 26.3.
3. **1.21.11** : premier jalon remappé ; `SavedDataType` à id texte.
4. **1.21.4** : `StoredData`, `DataWriter/DataReader`, `onRemove`.
5. **1.21.1** : en plus de 1.21.4, `closeMenu`, `InteractionResultHolder`, `ItemProperties.register` (accès élargi par Fabric API).

À tester en jeu sur 1.21.1 et 1.21.4 : mourir avec un objet au curseur et la grille remplie ; casser une tombe pleine en créatif opérateur ; `/setblock` sur une tombe ;
quitter sur l'écran de mort puis revenir ; redémarrer le serveur avec une tombe pleine ; vérifier que la tombe est visible.
