# Checklist de compilation / premier lancement — Soulgrave (26.2)

Liste ordonnée et dédupliquée de toutes les API et formats incertains de `docs/API_A_VERIFIER.md`, du plus risqué au moins risqué. Rien n'a été compilé.

Critères : **HAUT** = peut empêcher la compilation ou le chargement du mod, ou casser la fonction centrale (mort/tombe) ; **MOYEN** = erreur de compilation locale ou fonction secondaire dégradée ; **BAS** = cosmétique, ou nom très probable.
Les lignes marquées **[26.2]** sont données comme lues dans les sources 26.2 par `API_A_VERIFIER.md`. Les autres sont supposées.

Ordre de travail conseillé : `gradle wrapper --gradle-version 9.5.1`, confirmer les versions du build, puis compiler et corriger de haut en bas.

---

## HAUT

| # | API / format | Fichier(s) | Hypothèse | Alternative |
|---|---|---|---|---|
| H1 | Versions de build : `loom_version=1.17-SNAPSHOT`, `loader_version=0.19.3`, `fabric_api_version=0.155.2+26.2`, Gradle 9.5.1, plugin `net.fabricmc.fabric-loom` | `gradle.properties`, `build.gradle` | Annoncées pour 26.2 (blog Fabric, docs 26.2) ; la branche 26.2 va jusqu'à 0.161.2 | Confirmer sur https://fabricmc.net/develop |
| H2 | `fabricApi.configureTests { createSourceSet, modId, enableGameTests, enableClientGameTests, eula }` | `build.gradle` | Crée `src/gametest` | Supprimer le bloc si les GameTests ne sont pas utilisés ; sinon fournir `src/gametest/resources/fabric.mod.json` (id `soulgrave-gametest`) |
| H3 | Mixin `LivingEntity#dropAllDeathLoot(ServerLevel, DamageSource)` **[26.2]** ; `ServerPlayer.die` l'appelle et ne le redéfinit pas ; `compatibilityLevel: JAVA_25` **[26.2]** ; `defaultRequire: 1` | `mixin/LivingEntityDeathLootMixin.java`, `soulgrave.mixins.json` | Le mixin s'applique au HEAD | `Player#dropEquipment(ServerLevel)` |
| H4 | `Identifier` à la place de `ResourceLocation` : `Identifier.fromNamespaceAndPath`, `Identifier.tryParse`, `Identifier.withDefaultNamespace`, `ResourceKey#identifier()` (anciennement `location()`) | `Soulgrave`, `ItemRegistrar`, `KeyBinding`, `ModRegistries`, `DeathPointsData`, `ModCommands`, `ClientReceivers`, `GraveBlock`, payloads réseau | Renommage 1.21.11+ | `ResourceLocation.fromNamespaceAndPath` / `ResourceKey#location()` |
| H5 | `SavedDataType<>(Identifier id, Supplier, Codec, DataFixTypes)` + `getDataStorage().computeIfAbsent(SavedDataType)` ; `MinecraftServer.overworld().getDataStorage()` | `DeathPointsData` | Id en `Identifier` (`soulgrave:death_points`, source p261.md/SBD.java) ; 4e argument `null` accepté pour un mod | Id `String` selon la version ; `server.getLevel(Level.OVERWORLD)` |
| H6 | Écriture/lecture de la tombe : `saveAdditional(ValueOutput)`, `loadAdditional(ValueInput)`, `putInt/getIntOr` **[26.2]** ; `store/read(nom, codec)`, `ValueOutput.list(nom, codec)` + `TypedOutputList.add`, `ValueInput.listOrEmpty(nom, codec).stream()`, `getStringOr/getLongOr/getBooleanOr`, `putString/putLong/putBoolean` supposés | `GraveBlockEntity` | Noms identiques aux méthodes confirmées | Chercher les équivalents dans `ValueOutput`/`ValueInput` |
| H7 | `BlockEntity#preRemoveSideEffects(BlockPos, BlockState)` **[26.2]** : appelé sur casse, `/setblock` et `removeBlock` | `GraveBlockEntity` | Filet anti-perte du contenu | Tester ces trois cas ; sinon `BlockEntity#setRemoved` ou événement de casse |
| H8 | `ServerPlayer#doCloseContainer()` public | `DeathHandler` | Rend curseur et grille de craft sans fermer l'écran de mort | `player.containerMenu.removed(player)` puis `player.containerMenu = player.inventoryMenu` (ne pas utiliser `closeContainer()`) ; tester mort avec objet au curseur |
| H9 | Pièces jointes Fabric : `AttachmentRegistry.create(id, builder)`, `AttachmentType#identifier()`, `getAttached/setAttached/removeAttached` **[26.2]** ; `ServerPlayerEvents.COPY_FROM/AFTER_RESPAWN/JOIN` **[26.2]** | `SoulKeep`, `DeathHandler` | Restitution de `soul_bond`/siphon/`shadow_step` | Voir sources Fabric API 26.2 |
| H10 | `ServerPlayNetworking.registerGlobalReceiver/send`, `ClientPlayNetworking.registerGlobalReceiver/send`, `context.player()`, `context.client()` (réception déjà sur le thread client) ; **non confirmés** dans /tmp/ref | `ModNetwork`, `ClientReceivers` | Pas de renommage | Chercher l'équivalent dans fapi-26.2 |
| H11 | Renommages 26.x appliqués : `PayloadTypeRegistry.clientboundPlay()/serverboundPlay()` ; `Player#sendSystemMessage` / `sendOverlayMessage` (remplacent `displayClientMessage`, supprimé en 26.1) **[26.x]** | `ModNetwork`, `KeyAccess`, `GraveKeyItem`, `DeathCompassItem`, `RecallTabletItem`, `MasterKeyItem`, `ClientReceivers`, `GraveBlock`, `DeathHandler` | Confirmés dans p261.md / PTR.java | Si ancien nom resté quelque part, remplacer |
| H12 | `GameRules` dans `net.minecraft.world.level.gamerules` ; `getGameRules().get(...)` **[26.2]** ; constante `KEEP_INVENTORY` supposée | `DeathHandler` | Nom `KEEP_INVENTORY` | Chercher le champ dans la classe des règles |
| H13 | `ServerPlayer#getRespawnConfig()` (nullable), `RespawnConfig#respawnData()`, `RespawnData#pos()` **[26.2]** ; `RespawnData#dimension()` supposé ; `Level#getRespawnData()` **[26.x]** | `GravePlacer` | Repli de placement près du lit/spawn | Vérifier les accesseurs de `LevelData.RespawnData` |
| H14 | `EnchantmentHelper.getItemEnchantmentLevel(Holder, ItemInstance)` **[26.x]** ; `EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)` ; `registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(ResourceKey)` | `DeathHandler` | Lecture des enchantements de datapack | Adapter la signature (stack vs instance) |
| H15 | `LootTableEvents.MODIFY` (v3), `LootTableSource#isBuiltin` **[26.2]** ; `NestedLootTable.lootTableReference(ResourceKey)`, `LootPool.lootPool()` supposés | `ModRegistries` | Injection du butin de la clé spéciale et des fragments | Voir signature réelle ; ARCHITECTURE.md contient un exemple de référence |
| H16 | `Item.Properties#setId(ResourceKey<Item>)` (obligatoire avant `new Item`), `.component(...)`, `.rarity`, `.stacksTo` ; `useBlockDescriptionPrefix` et `BlockBehaviour.Properties#setId` **[26.2]** | `ItemRegistrar`, `ModRegistries` | Obligatoire depuis 1.21.2 | — |
| H17 | Composant d'objet : `DataComponentType.<T>builder().persistent(Codec).networkSynchronized(StreamCodec).build()` ; `networkSynchronized` attend peut-être `StreamCodec<? super RegistryFriendlyByteBuf, T>` ; `Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, ...)` | `KeyBinding` | `StreamCodec<ByteBuf, T>` passe | Adapter le type du StreamCodec |
| H18 | Format des recettes 1.21.2+ : ingrédients en chaînes, `result` `{id,count}`, `category` ; **`grave_key` : motif `["GF","I","I"]` à lignes de largeurs différentes (constat de lecture, hors API_A_VERIFIER)** | `data/soulgrave/recipe/*.json` | Format valide pour le reste | Corriger `grave_key` : `"GF"`, `"I "`, `"I "` |
| H19 | Dossiers de données au **singulier** (`recipe`, `loot_table`, `enchantment`, `advancement`, `tags/item`, `tags/enchantment`, `tags/block`) | `data/` | Convention 1.21+ | Vérifier chaque dossier sous 26.2 |
| H20 | Enchantements data-driven : champs `supported_items`, `slots` (`any`, `armor`, `feet`, `mainhand`), `min_cost`/`max_cost` (`base`, `per_level_above_first`), `anvil_cost`, `weight`, `max_level`, `exclusive_set`, `effects: {}` | `data/soulgrave/enchantment/*.json` | Format 1.21+ | Si `effects` doit contenir un composant, utiliser des composants vanilla (`minecraft:attributes`...) |
| H21 | Tags d'objets vanilla référencés : `#minecraft:enchantable/durability|armor|foot_armor|mining|equippable`, `#minecraft:trimmable_armor` | `tags/item/soul_bond_items.json`, enchantements | Tous existent | Un tag inexistant fait échouer le chargement des données : vérifier chacun |

## MOYEN

| # | API / format | Fichier(s) | Hypothèse | Alternative |
|---|---|---|---|---|
| M1 | `BaseEntityBlock#codec()`, `useItemOn`, `useWithoutItem`, `InteractionResult.PASS/SUCCESS` **[26.2]** ; `InteractionResult.TRY_WITH_EMPTY_HAND` supposé | `GraveBlock` | — | Constante équivalente |
| M2 | `Item#use(Level,Player,InteractionHand)` et `Item#useOn(UseOnContext)` renvoient `InteractionResult` ; `Level#isClientSide()` en méthode | items | Modèle 1.21.2+ | Champ `level.isClientSide` |
| M3 | `Item#inventoryTick(ItemStack, ServerLevel, Entity, EquipmentSlot)` (`@Nullable EquipmentSlot`) | `DeathCompassItem` | Signature 1.21.5+ | Adapter ; c'est la mise à jour de la boussole |
| M4 | `LodestoneTracker(Optional<GlobalPos>, boolean)` dans `net.minecraft.world.item.component`, `DataComponents.LODESTONE_TRACKER` | `DeathCompassItem`, `ItemRegistrar` | — | — |
| M5 | `StreamCodec.composite(...)` avec `ByteBufCodecs.optional(...)`, `UUIDUtil.STREAM_CODEC`, `UUIDUtil.CODEC`, `GlobalPos.STREAM_CODEC`, `GlobalPos.CODEC` | `KeyBinding` | Noms supposés | Équivalents dans `UUIDUtil`/`GlobalPos` |
| M6 | `StreamCodec.of(encoder, decoder)` (lambdas buf, valeur / buf) ; `StreamCodec.unit(T)` ; `ItemStack.OPTIONAL_LIST_STREAM_CODEC` ; `Level.RESOURCE_KEY_CODEC` ; `BlockPos.CODEC` | payloads réseau, `GraveBlockEntity` | — | `StreamCodec.ofMember` |
| M7 | `FriendlyByteBuf#writeResourceKey/readResourceKey(ResourceKey<? extends Registry>)`, `writeUUID/readUUID`, `writeBlockPos/readBlockPos`, `writeVarLong` | payloads réseau | — | Utiliser les codecs de flux (`UUIDUtil.STREAM_CODEC`, `BlockPos.STREAM_CODEC`) |
| M8 | `CreativeModeTabEvents.modifyOutputEvent(...)` (`net.fabricmc.fabric.api.creativetab.v1`) ; `FabricCreativeModeTabOutput#accept(Item)` supposé hérité de `CreativeModeTab.Output` (devenu `protected`) | `ItemRegistrar` | Confirmé CMTE.java pour l'événement | `output.accept(ItemStack)` / `acceptAll` |
| M9 | `CommandSourceStack.sendSuccess(Supplier<Component>, boolean)`, `sendFailure`, `getPlayerOrException`, `EntityArgument.getPlayer` | `ModCommands` | — | — |
| M10 | `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)` dans `.requires(...)` | `ModCommands` | Forme 1.21.11+ | `src -> src.hasPermission(2)` |
| M11 | `player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)` (paquet `net.minecraft.server.permissions`) | `GraveInteractions` | Système introduit en 1.21.11 | Ancien `hasPermissions(2)` |
| M12 | `PlayerBlockBreakEvents.BEFORE`, `UseBlockCallback` **[26.2]** | `GraveInteractions` | — | — |
| M13 | `ServerPlayer#teleportTo(ServerLevel, double, double, double, Set<Relative>, float, float, boolean)` | `RecallTabletItem` | Signature 1.21.2+ ; retour ignoré, garde-fou `player.level() != target` | Adapter les arguments |
| M14 | `ServerPlayer#giveExperienceLevels(int)` (négatif accepté), `giveExperiencePoints`, `experienceLevel`, `getAbilities().instabuild`, `hasInfiniteMaterials()` | `RecallTabletItem`, `GraveRecovery` | — | — |
| M15 | `Stats.PLAY_TIME` + `Stats.CUSTOM.get(...)` + `ServerPlayer.getStats().getValue(Stat)` | `DeathHandler`, `ModCommands` | — | `Stats.PLAY_ONE_MINUTE` |
| M16 | `ServerPlayer.getGameProfile().name()` (record GameProfile 1.21.9+) | `DeathHandler`, `KeyAccess` | — | `getName().getString()` |
| M17 | `player.level().getServer()` (nullable), `MinecraftServer.getTickCount()`, `ServerLevel#getMinY()/getMaxY()` | divers | — | `getMinBuildHeight()/getMaxBuildHeight()` |
| M18 | `ServerPlayConnectionEvents.DISCONNECT` avec `handler.getPlayer()` | `ModNetwork` | — | — |
| M19 | `Level#mayInteract(Entity, BlockPos)`, `Level#isLoaded`, `dimensionType().hasCeiling()/logicalHeight()`, `BlockState#canBeReplaced()` sans argument, `isFaceSturdy`, `Level#addParticle` | `GravePlacer`, `GraveBlock` | — | — |
| M20 | `level.getWorldBorder().isWithinBounds(BlockPos)`, `BlockState#getCollisionShape(level,pos)`, `BlockTags.FIRE/CAMPFIRES`, `FluidTags.LAVA`, `Direction.Plane.HORIZONTAL` | `RecallTabletItem`, `GravePlacer` | — | — |
| M21 | `Inventory` : `getContainerSize/getItem/setItem/add/getFreeSlot/setChanged` ; les index d'équipement sont couverts par `setItem` | `DeathHandler`, `GraveRecovery` | — | Tester la mort avec armure et main secondaire |
| M22 | `ItemEntity#setExtendedLifetime/setUnlimitedLifetime/setDefaultPickUpDelay`, `ExperienceOrb.award(ServerLevel, Vec3, int)`, `MobEffects.SPEED` | `GraveRecovery`, `DeathHandler` | — | — |
| M23 | `BlockBehaviour.Properties` : `strength`, `noLootTable`, `pushReaction(PushReaction.BLOCK)`, `lightLevel`, `noOcclusion`, `mapColor` ; `Block#animateTick`, `BlockBehaviour#tick(BlockState, ServerLevel, BlockPos, RandomSource)`, `Level#scheduleTick(BlockPos, Block, int)` | `ModRegistries`, `GraveBlock` | — | — |
| M24 | `MinecraftServer#getAdvancements().get(Identifier)` et `PlayerAdvancements#award(AdvancementHolder, String)` (seul `server.getAdvancements()` apparaît dans np-PlayerList.patch) | `AdvancementHelper` | Accorde `first_grave`, `recovered`, `engraved_key` | Critère de déclencheur custom |
| M25 | Advancements : `display.icon` = `{"id":...}` ; `inventory_changed` avec `items:[{items:"id"}]` ; `first_grave`/`recovered`/`engraved_key` en `minecraft:impossible` | `data/soulgrave/advancement/*.json` | Format 1.21+ | — |
| M26 | Tags d'enchantement vanilla étendus (`replace:false`) : `in_enchanting_table`, `tradeable`, `non_treasure`, `curse`, `treasure`, `on_random_loot` : existence et noms à vérifier ; tags `soulgrave:` équivalents (`exclusive_set/soul_saving`...) | `data/minecraft/tags/enchantment/`, `data/soulgrave/tags/enchantment/` | — | Un nom différent (ex. `minecraft:tradeable`) : adapter |
| M27 | `items/death_compass.json` en `minecraft:range_dispatch` sur `minecraft:compass` (`target: lodestone`, `wobble`, `fallback`) avec les modèles `minecraft:item/compass_00`…`compass_31` | `assets/soulgrave/items/death_compass.json` | Fichier de référence `assets/minecraft/items/compass.json` non disponible ici | Comparer avec le jeu cible (1.21.4+/26.2) |
| M28 | Accesseurs échangés entre lots : getters de `SoulgraveConfig` style record (`masterKeyEnabled()`...) ; `GraveBlockEntity` : `graveId()`, `owner()`, `getBlockPos()`, `ownerName()` ; `DeathPoint` : `dimension()`, `pos()` | `ItemConfig`, `ModNetwork`... | Vérifiés dans l'intégration (7/7 getters) | Corriger `ItemConfig` seul si les noms changent |

## BAS

| # | API / format | Fichier(s) | Hypothèse | Alternative |
|---|---|---|---|---|
| B1 | `Item#appendHoverText(ItemStack, Item.TooltipContext, TooltipDisplay, Consumer<Component>, TooltipFlag)` | `GraveKeyItem` | Signature 1.21.5+ ; purement cosmétique | Supprimer l'override |
| B2 | `BuiltInRegistries.PARTICLE_TYPE.getValue(Identifier)` (anciennement `get`) | `GraveBlock` | — | `get(...)` |
| B3 | `ParticleProviderRegistry.getInstance().register(type, EndRodParticle.Provider::new)` **[26.2]** ; `particles/grave_ambient.json` | `SoulgraveClient`, assets | — | Autre fabrique de particule |
| B4 | `ClientPlayNetworking`/`Player.sendSystemMessage` côté client, `ItemStack.getHoverName()` | `ClientReceivers` | — | — |
| B5 | `assets/soulgrave/items/*.json` : `{"model":{"type":"minecraft:model","model":...}}` (1.21.4+) | assets | — | — |
| B6 | Advancement `root` : `background` = `minecraft:textures/gui/advancements/backgrounds/stone.png` | `advancement/root.json` | Chemin peut avoir changé | `minecraft:gui/advancements/backgrounds/stone` |
| B7 | Tags de blocs `minecraft:dragon_immune` et `minecraft:wither_immune` existent encore en 26.2 (seul `wither_immune_to` figure dans les notes de migration, pour autre chose) | `data/minecraft/tags/block/*.json` | Sans effet si le tag n'existe plus | Supprimer les fichiers ; le bloc reste incassable par sa dureté |
| B8 | Clés de langue : `soulgrave.command.list.none` / `.list.header` reçoivent un argument de plus que le texte ; clés `command.soulgrave.*` orphelines | `lang/en_us.json`, `lang/fr_fr.json` | Inoffensif | Nettoyer |
| B9 | Licence `All-Rights-Reserved` dans `fabric.mod.json` | `fabric.mod.json` | Provisoire | À choisir par l'auteur |

---

## Multi-version

Source : `docs/MULTIVERSION_CODE.md`. Aucune compilation réelle : seules les variantes générées ont été compilées par `javac` contre des ébauches écrites à la main. Seul 26.2 est validé en CI.

| Jalon | Risques à la première compilation / en jeu |
|---|---|
| 26.3 | `registries.getOrThrow(...)` dans l'événement de butin (`NestedLootTable` prend un `Holder`) ; codecs de blocs supprimés (`GraveBlock`) ; `PushReaction.IMMOVEABLE` ; `makeMockServerPlayerInLevel` des GameTests supposé présent (non lu) ; Fabric API 0.170.0 à reconfirmer |
| 26.1.2 | rien de propre à cette version ; mêmes réserves GameTest que 26.3 ; id de `SavedDataType` en `Identifier` (fichier `data/soulgrave/death_points.dat`) |
| 1.21.11 | premier jalon remappé (`fabric-loom-remap`) ; `SavedDataType` à id texte ; pas de GameTest ; mort testée à la main seulement |
| 1.21.4 | `StoredData` (`SavedData.Factory`), `DataWriter/DataReader` (NBT manuel), `onRemove` du bloc ; `ServerPlayConnectionEvents.JOIN` ; réapparition (`getRespawnPosition`) ; `closeMenu` range dans l'inventaire ; pas de GameTest |
| 1.21.1 | tout 1.21.4 + `closeMenu` (objets du curseur/grille peuvent tomber au sol), `InteractionResultHolder`, `ItemProperties.register` (aiguille de la boussole), `getRenderShape` (bloc invisible si non redéfini), recettes/advancement en overlay ; pas de GameTest |

À tester en jeu sur 1.21.1 et 1.21.4 : mourir avec un objet au curseur et la grille remplie ; casser une tombe pleine en créatif opérateur ; `/setblock` sur une tombe ; quitter sur l'écran de mort puis revenir ; redémarrer le serveur avec une tombe pleine ; vérifier que la tombe est visible.

Mise à jour de monde : les objets rangés dans les tombes ne sont pas convertis (récupérer les tombes avant) ; le suivi des points de mort repart de zéro entre 1.21.x et 26.x.

---

## Tests manuels à faire après compilation
- Mourir avec un objet au curseur et la grille de craft remplie (H8).
- Briser la tombe en créatif opérateur, `/setblock`, `removeBlock` : le contenu doit tomber au sol (H7).
- Mourir avec armure, main secondaire, objets `soul_bond`, `curse_of_death` ; reconnexion sur l'écran de mort (H9).
- Graver une clé vierge sur sa propre tombe, puis ouvrir avec un autre joueur (M1, M2).
- Tablette : cooldown, niveaux d'XP insuffisants, destination non sûre (rien consommé) (M13).
- Charger le monde avec le datapack : aucune erreur de recette, de tag ou d'enchantement dans le journal (H18 à H21, M25, M26).
