
## Lot D (données / assets)
- Dossiers 1.21+ au SINGULIER : `recipe`, `loot_table`, `enchantment`, `advancement`, `tags/item`, `tags/enchantment` — à vérifier pour 26.2.
- Enchantements : `supported_items`/`primary_items` en tag `#...`, `slots` (`any`, `armor`, `feet`, `mainhand`), `min_cost`/`max_cost` (`base`, `per_level_above_first`), `anvil_cost`, `weight`, `max_level`, `exclusive_set` en tag `#soulgrave:exclusive_set/soul_saving`. `effects` laissé `{}` : tout le comportement est en Java (lot A) ; alternative : composants d'effet vanilla (`minecraft:attributes`...).
- Tags item vanilla référencés : `#minecraft:enchantable/durability|armor|foot_armor|mining|equippable`, `#minecraft:trimmable_armor` (vérifier que chaque tag existe ; `soul_bond_items` référence `enchantable/equippable`).
- Tags d'enchantement vanilla étendus (`replace:false`) : `in_enchanting_table`, `tradeable`, `non_treasure`, `curse`, `treasure`, `on_random_loot` — noms/existence à vérifier ; certains peuvent s'appeler autrement (ex. `minecraft:tradeable`).
- Recettes : ingrédients en chaînes (`"minecraft:gold_ingot"`) et `result` `{id,count}` = format 1.21.2+. `category` = `misc`/`equipment`.
- Advancements : `display.icon` = `{"id":...}` ; `background` = `minecraft:textures/gui/advancements/backgrounds/stone.png` (chemin peut avoir changé : `minecraft:gui/advancements/backgrounds/stone`) ; `inventory_changed` avec `items:[{items:"id"}]` (1.21+). `first_grave`, `recovered`, `engraved_key` utilisent `minecraft:impossible` : **à accorder en Java** (A : `first_grave` à la création de tombe, `recovered` dans `GraveRecovery`; C : `engraved_key` au gravage) via `player.getAdvancements().award(holder, "trigger")` (ids `soulgrave:first_grave`, etc.). Alternative : critère de déclencheur custom.
- Items assets : `assets/soulgrave/items/*.json` `{"model":{"type":"minecraft:model","model":...}}` (1.21.4+). Particule : `particles/grave_ambient.json`.
- Loot table bloc `soulgrave:blocks/grave` vide (pas de drop). Lot A doit référencer son id si besoin.
- **Butin : mécanisme choisi = injection Java via Fabric API `LootTableEvents.MODIFY`** (aucun mécanisme purement data en vanilla). Tables fournies : `soulgrave:inject/master_key_rare` (3 %, clé maîtresse) et `soulgrave:inject/soul_fragments`. À brancher par le lot A (ou C) :
```java
LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
  if (!source.isBuiltin()) return;
  String p = key.identifier().toString(); // ResourceKey#location() sur anciens mappings
  if (Set.of("minecraft:chests/simple_dungeon","minecraft:chests/bastion_treasure","minecraft:chests/ancient_city").contains(p))
    builder.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("soulgrave","inject/master_key_rare")))));
  if (Set.of("minecraft:chests/ancient_city","minecraft:chests/bastion_other","minecraft:chests/simple_dungeon").contains(p))
    builder.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("soulgrave","inject/soul_fragments")))));
});
```
  Incertitudes : signature de `LootTableEvents.MODIFY`, `NestedLootTable.lootTableReference`, `LootPool.lootPool()`, `ResourceLocation` vs `Identifier`. Le butin doit respecter `masterKeyEnabled` (ignorer l'injection si désactivé). Pas de recette de clé maîtresse (butin/commande admin seulement).
- Clés de lang attendues par B/C : voir `assets/soulgrave/lang/en_us.json` (préfixes `message.`, `command.`, `gui.`, `tooltip.`, `advancements.`, `key.`). Enchantements : `enchantment.soulgrave.<id>` (+ `.desc`, non vanilla).

## Lot B
- `SavedDataType<>(String id, Supplier, Codec, DataFixTypes)` + `DataStorage.computeIfAbsent(SavedDataType)` (DeathPointsData) : hypothèse 1.21.5+ ; 4ᵉ argument `null` accepté pour un mod ; si l'id doit être un `Identifier`, utiliser `Identifier.fromNamespaceAndPath("soulgrave","death_points")`.
- `MinecraftServer.overworld().getDataStorage()` : hypothèse OK ; alternative `server.getLevel(Level.OVERWORLD)`.
- `Identifier` / `Identifier.fromNamespaceAndPath` (payload types) : hypothèse renommage 1.21.11 de `ResourceLocation` ; alternative `ResourceLocation.fromNamespaceAndPath`.
- `ResourceKey#identifier()` (ModCommands, ClientReceivers, anciennement `location()`).
- `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)` dans `.requires(...)` ; alternative `src -> src.hasPermission(2)`.
- `Stats.PLAY_TIME` + `Stats.CUSTOM.get(...)` + `ServerPlayer.getStats().getValue(Stat)` ; alternative `Stats.PLAY_ONE_MINUTE`.
- `StreamCodec.of(encoder, decoder)` avec lambdas (buf, valeur) / (buf) ; alternative `StreamCodec.ofMember`.
- `FriendlyByteBuf#writeResourceKey/readResourceKey(ResourceKey<? extends Registry>)`, `writeUUID/readUUID`, `writeBlockPos/readBlockPos`, `writeVarLong`.
- `StreamCodec.unit(T)`, `ItemStack.OPTIONAL_LIST_STREAM_CODEC`, `UUIDUtil.STREAM_CODEC`, `UUIDUtil.CODEC`, `Level.RESOURCE_KEY_CODEC`, `BlockPos.CODEC`.
- `PayloadTypeRegistry.playS2C()/playC2S().register`, `ServerPlayNetworking.registerGlobalReceiver(type, (payload, ctx))`, `context.player()`, `ClientPlayNetworking.registerGlobalReceiver` + `context.client()` (réception déjà sur le thread client).
- `ServerPlayConnectionEvents.DISCONNECT` avec `handler.getPlayer()` ; `ServerPlayer.level().getServer()` ; `MinecraftServer.getTickCount()`.
- `ServerPlayer.getGameProfile().name()` (record GameProfile 1.21.9+ : `name()` et non `getName()`).
- `CommandSourceStack.sendSuccess(Supplier<Component>, boolean)`, `sendFailure`, `getPlayerOrException`, `EntityArgument.getPlayer`.
- `Player.displayClientMessage(Component, boolean)` (client), `ItemStack.getHoverName()`.
- Lot B ← lot A : `GraveBlockEntity` n'expose pas `ownerName()`/`level()`/`xp()` : l'aperçu résout le nom via le joueur en ligne.

## Lot C (items : clés, boussole, tablette)
- `Identifier.fromNamespaceAndPath(String,String)` / `ResourceKey.identifier()` — hypothèse : `ResourceLocation` renommé `Identifier` (1.21.11+) ; sinon `ResourceLocation.fromNamespaceAndPath` / `ResourceKey.location()`.
- `Item.Properties#setId(ResourceKey<Item>)`, `.component(type, value)`, `.rarity`, `.stacksTo` — obligatoire depuis 1.21.2 avant `new Item(props)`.
- `DataComponentType.<T>builder().persistent(Codec).networkSynchronized(StreamCodec).build()` + `Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id, type)` ; `networkSynchronized` attend peut-être `StreamCodec<? super RegistryFriendlyByteBuf, T>` (j'ai `StreamCodec<ByteBuf, T>`, devrait passer).
- `StreamCodec.composite(c1,g1,c2,g2,c3,g3,ctor)` avec `ByteBufCodecs.optional(...)`, `UUIDUtil.STREAM_CODEC`, `GlobalPos.STREAM_CODEC`, `UUIDUtil.CODEC`, `GlobalPos.CODEC` — noms supposés.
- `Item#use(Level,Player,InteractionHand)` renvoie `InteractionResult` ; `Item#useOn(UseOnContext)` idem (modèle 1.21.2+). `Level#isClientSide()` en méthode (sinon champ `level.isClientSide`).
- `Item#appendHoverText(ItemStack, Item.TooltipContext, TooltipDisplay, Consumer<Component>, TooltipFlag)` — signature 1.21.5+ ; si différente, supprimer l'override (purement cosmétique, GraveKeyItem).
- `Item#inventoryTick(ItemStack, ServerLevel, Entity, EquipmentSlot)` — signature 1.21.5+ (`@Nullable EquipmentSlot`) ; c'est la mise à jour de la boussole.
- `LodestoneTracker(Optional<GlobalPos>, boolean)` dans `net.minecraft.world.item.component`, `DataComponents.LODESTONE_TRACKER`.
- `ServerPlayer#teleportTo(ServerLevel, double, double, double, Set<Relative>, float, float, boolean)` — signature 1.21.2+ (type du Set : `Set<Relative>` ; `Set.of()` infère). Retour ignoré ; garde-fou par `player.level() != target`.
- `ServerPlayer#giveExperienceLevels(int)` (négatif accepté), `experienceLevel`, `getAbilities().instabuild`, `displayClientMessage(Component, boolean)`.
- `player.getGameProfile().name()` (record authlib récent) ; sinon `getName().getString()`.
- `player.level().getServer()` (Level#getServer, nullable) ; `ServerLevel#getMinY()/getMaxY()` (sinon `getMinBuildHeight()/getMaxBuildHeight()`).
- `level.getWorldBorder().isWithinBounds(BlockPos)`, `BlockState#isFaceSturdy(level,pos,Direction)`, `getCollisionShape(level,pos)`, `BlockTags.FIRE/CAMPFIRES`, `FluidTags.LAVA`, `Direction.Plane.HORIZONTAL`.
- `ItemGroupEvents.modifyEntriesEvent(ResourceKey<CreativeModeTab>)` avec `CreativeModeTabs.TOOLS_AND_UTILITIES / INGREDIENTS` (Fabric API itemgroup v1).
- Getters de `SoulgraveConfig` supposés style record (`masterKeyEnabled()`…) : centralisé dans `item/ItemConfig.java`.
- Accesseurs `GraveBlockEntity` : `graveId()`, `owner()`, `getBlockPos()` ; `DeathPoint` : `dimension()`, `pos()` ; `DeathPointsData.get(MinecraftServer)`.
- Dépendance lot A : `GraveBlock.useItemOn` doit laisser passer (`PASS`) ou appeler `GraveKeyItem.tryEngrave(ServerPlayer, ItemStack, GraveBlockEntity)` quand l'objet tenu est une clé de tombe.

## Recoupement langue (clés de traduction)
- Clés de code `soulgrave.command.*`, `soulgrave.client.*`, `soulgrave.rule.*` (préfixe « soulgrave. ») ≠ clés du fichier `command.soulgrave.*` : les deux coexistent désormais dans les deux langues (les `command.soulgrave.*` d'origine ne sont plus référencés par le Java, à nettoyer par le lot A/B).
- 41 clés ajoutées dans chaque langue (+4 alias `soulgrave.command.*`) ; `en_us` et `fr_fr` ont le même jeu de clés.
- Clés orphelines (présentes dans la lang, jamais référencées dans le Java) : `message.soulgrave.grave_*`, `message.soulgrave.compass_*`, `message.soulgrave.key_*`, `message.soulgrave.recall_*`, `message.soulgrave.master_key_*` (anciens noms en `_`, doublons des clés `.` ajoutées), `tooltip.soulgrave.key.unbound|bound_*`, `tooltip.soulgrave.master_key|death_compass|recall_tablet*|soul_fragment|grave.*`, `command.soulgrave.*` (doublons des `soulgrave.command.*`), `item.soulgrave.*` (non utilisées en Java, probablement via le registre).
- Arguments : clés ajoutées avec positions explicites (`%1$s`…) quand l'ordre Java diffère (admin.list.header, admin.level, entry, client.list.entry, compass.target, key.grave).
- Doute : `soulgrave.command.list.none` reçoit un argument Java (nom du joueur) que le texte n'utilise pas ; `soulgrave.command.list.header` reçoit 2 arguments (count, nom) alors que le texte n'en utilise qu'un (le nom est ignoré).
- Doute : `items/death_compass.json` réécrit en `minecraft:range_dispatch` sur `minecraft:compass` (`target: lodestone`, `wobble`) avec les modèles `minecraft:item/compass_00`…`compass_31`. Le fichier de référence `assets/minecraft/items/compass.json` n'est pas présent ici : noms de modèles et champs (`wobble`, `fallback`) à vérifier contre le jeu cible (1.21.4+/26.2).

## Lot A (build, bloc, mort, récupération)
Légende : **[source 26.2]** = lu dans les sources publiques de la branche 26.2 (Fabric API, docs Fabric, patchs NeoForge) ; sans marque = supposé d'après les versions précédentes. Rien n'a été compilé.

### Construction
- `loom_version=1.17-SNAPSHOT`, `loader_version=0.19.3`, Gradle 9.5.1 : annoncés par le blog Fabric pour 26.2. `fabric_api_version=0.155.2+26.2` : version utilisée par les docs Fabric 26.2 (la branche 26.2 est montée jusqu'à 0.161.2). À confirmer sur https://fabricmc.net/develop.
- Pas de `gradlew` dans le projet (binaire non téléchargeable ici) : lancer `gradle wrapper --gradle-version 9.5.1`.
- `fabricApi.configureTests { ... }` : crée `src/gametest` ; le lot E doit y fournir `src/gametest/resources/fabric.mod.json` avec l'id `soulgrave-gametest`.
- Licence `All-Rights-Reserved` dans `fabric.mod.json` : valeur provisoire, à choisir par l'auteur.

### Mixin (un seul)
- `LivingEntity#dropAllDeathLoot(ServerLevel, DamageSource)` **[source 26.2]**. À vérifier : `ServerPlayer.die` l'appelle bien et ne le redéfinit pas. Alternative : `Player#dropEquipment(ServerLevel)`.
- `compatibilityLevel: JAVA_25` **[source 26.2]**.

### Bloc et BlockEntity
- `BaseEntityBlock#codec()`, `useItemOn`, `useWithoutItem`, `InteractionResult.PASS/SUCCESS` **[source 26.2]** ; `InteractionResult.TRY_WITH_EMPTY_HAND` supposé.
- `saveAdditional(ValueOutput)`, `loadAdditional(ValueInput)`, `putInt/getIntOr` **[source 26.2]** ; `store/read(nom, codec)`, `ValueOutput.list(nom, codec)` + `TypedOutputList.add`, `ValueInput.listOrEmpty(nom, codec).stream()`, `getStringOr/getLongOr/getBooleanOr` supposés.
- `BlockEntity#preRemoveSideEffects(BlockPos, BlockState)` **[source 26.2]** : filet anti-perte. Vérifier qu'il est appelé sur casse, `/setblock` et `removeBlock`.
- `Block#animateTick`, `BlockBehaviour#tick(BlockState, ServerLevel, BlockPos, RandomSource)`, `Level#scheduleTick(BlockPos, Block, int)`.
- `Properties` : `strength`, `noLootTable`, `pushReaction(PushReaction.BLOCK)`, `lightLevel`, `noOcclusion`, `mapColor` ; `setId` et `useBlockDescriptionPrefix` **[source 26.2]**.
- `BuiltInRegistries.PARTICLE_TYPE.getValue(Identifier)` (anciennement `get`), `Identifier.tryParse`, `Level#addParticle`.
- `player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)` (paquet `net.minecraft.server.permissions`) : système introduit en 1.21.11.
- `Player#sendSystemMessage` / `sendOverlayMessage` **[source 26.x]** : remplacent `displayClientMessage`, supprimé en 26.1.

### Mort, placement, réapparition
- `ServerPlayer#doCloseContainer()` public (sinon : `player.containerMenu.removed(player)` puis `player.containerMenu = player.inventoryMenu`). Ne pas utiliser `closeContainer()`, qui fermerait l'écran de mort. Tester : mourir avec un objet au curseur et la grille de craft remplie.
- `Inventory` : `getContainerSize/getItem/setItem/add/getFreeSlot/setChanged` ; les index d'équipement doivent être couverts par `setItem`.
- `EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)` (malédiction de disparition) ; `EnchantmentHelper.getItemEnchantmentLevel(Holder, ItemInstance)` **[source 26.x]** ; `registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(ResourceKey)`.
- `GameRules` dans `net.minecraft.world.level.gamerules`, `getGameRules().get(...)` **[source 26.2]** ; nom `KEEP_INVENTORY` supposé.
- `ServerPlayer#getRespawnConfig()` nullable, `RespawnConfig#respawnData()` et `RespawnData#pos()` **[source 26.2]** ; `RespawnData#dimension()` supposé ; `Level#getRespawnData()` **[source 26.x]**.
- `Level#mayInteract(Entity, BlockPos)` (protection du spawn, bordure), `Level#isLoaded`, `getMinY/getMaxY`, `dimensionType().hasCeiling()/logicalHeight()`, `BlockState#canBeReplaced()` sans argument, `isFaceSturdy`.
- `ItemEntity#setExtendedLifetime/setUnlimitedLifetime/setDefaultPickUpDelay`, `ExperienceOrb.award(ServerLevel, Vec3, int)`, `ServerPlayer#giveExperiencePoints`, `MobEffects.SPEED`, `Stats.PLAY_TIME`.
- `AttachmentRegistry.create(id, builder)`, `AttachmentType#identifier()`, `getAttached/setAttached/removeAttached` **[source 26.2]**.
- `ServerPlayerEvents.COPY_FROM/AFTER_RESPAWN/JOIN`, `UseBlockCallback`, `PlayerBlockBreakEvents.BEFORE` **[source 26.2]**.
- `LootTableEvents.MODIFY` (v3) et `LootTableSource#isBuiltin` **[source 26.2]** ; `NestedLootTable.lootTableReference(ResourceKey)` supposé.
- `MinecraftServer#getAdvancements().get(Identifier)`, `PlayerAdvancements#award(AdvancementHolder, String)`.
- Client : `ParticleProviderRegistry.getInstance().register(type, EndRodParticle.Provider::new)` **[source 26.2]**.

### Limites connues
- Arrêt brutal du serveur : le chunk de la tombe et le fichier du joueur ne sont pas écrits au même instant. Selon la dernière sauvegarde, on peut retrouver un état antérieur (perte ou doublon). Minecraft n'offre pas de transaction commune aux deux.
- Un client sans le mod ne peut pas rejoindre le serveur : le bloc et les objets sont dans les registres synchronisés.

## Intégration (cohérence inter-lots, 2026-12-22)

### Renommages 26.x appliqués (confirmés par /tmp/ref)
- `Player#displayClientMessage(c, true|false)` → `sendOverlayMessage(c)` / `sendSystemMessage(c)` : 6 fichiers (KeyAccess, GraveKeyItem, DeathCompassItem, RecallTabletItem, MasterKeyItem, ClientReceivers). Source : p261.md (« split into sendSystemMessage … sendOverlayMessage ») + CB-26.2.java.
- `PayloadTypeRegistry.playS2C()/playC2S()` → `clientboundPlay()/serverboundPlay()` (ModNetwork). Source : PTR.java.
- `ItemGroupEvents.modifyEntriesEvent` → `CreativeModeTabEvents.modifyOutputEvent` (`net.fabricmc.fabric.api.creativetab.v1`, ItemRegistrar). Source : CMTE.java, MB-26.2.java. Le callback reçoit un `FabricCreativeModeTabOutput` : `accept(Item)` supposé hérité de `CreativeModeTab.Output` (p261 note que `Output` est devenu `protected` : à vérifier à la compilation, sinon utiliser `output.accept(ItemStack)` / `acceptAll`).
- `SavedDataType` : 1er argument = `Identifier` (DeathPointsData.ID = `soulgrave:death_points`, fichier `data/soulgrave/death_points.dat`). Source : p261.md, SBD.java. Changement de nom de fichier par rapport à la version String : aucune donnée existante (jamais lancé).
- NON confirmables dans /tmp/ref, laissés tels quels (lignes conservées plus haut) : `ServerPlayNetworking.registerGlobalReceiver/send`, `ClientPlayNetworking.*` (aucun renommage trouvé dans les notes de migration ni dans fapi-26.2), `MinecraftServer#getAdvancements().get(Identifier)` + `PlayerAdvancements#award` (seul `server.getAdvancements()` apparaît dans np-PlayerList.patch).

### Corrections de cohérence
- `GraveBlock.useItemOn` : la clé était laissée à l'objet seulement si `binding.isBlank()`. Or le clic droit dans le vide (GraveKeyItem.use) lie la clé au propriétaire ⇒ elle n'était plus « vierge » et ne pouvait donc plus jamais être gravée (le clic ouvrait la tombe). Condition remplacée par `binding.graveId().isEmpty()`.
- `ModNetwork.sendPreview` : utilise `GraveBlockEntity.ownerName()` (désormais exposé par le lot A) au lieu de la recherche du joueur en ligne.
- Vérifié sans modification : ItemConfig ↔ getters de SoulgraveConfig (7/7 présents), `GraveLevels.stats/levelFor`, `LevelStats` (champs utilisés présents), `KeyAccess.hasValidKey/tryUseMasterKey` appelés par `GraveBlockEntity.canOpen` / `GraveBlock.open`, `GraveKeyItem.tryEngrave` appelé par `GraveKeyItem.useOn` (A laisse passer via `PASS`), `ItemRegistrar.register()` via `ModRegistries.register()` (idempotent), `ClientReceivers.register()` dans `SoulgraveClient`, `ModNetwork.registerPayloads()` / `ModCommands.register()` / `GraveInteractions.register()` / `DeathHandler.register()` dans `Soulgrave.onInitialize`, `DeathPointsData.add` + `incrementDeaths` (DeathHandler) et `markCollected` (GraveRecovery.remove / dropAll).
- Imports `fr.matheo.soulgrave.*` : 52 classes, aucune référence à une classe absente. Aucun doublon d'enregistrement (bloc, BlockEntityType, particule, BlockItem `grave` : ModRegistries ; 5 items + composant `key_binding` : ItemRegistrar/KeyBinding ; un seul `LootTableEvents.MODIFY`, un seul `COPY_FROM`).

### Données
- Ajout : `data/minecraft/tags/block/dragon_immune.json` et `wither_immune.json` (`soulgrave:grave`, `replace:false`). À vérifier : ces tags `minecraft:dragon_immune` / `minecraft:wither_immune` existent toujours en 26.2 (non retrouvés dans les notes de migration ; seul `wither_immune_to`, nouveau en 26.2, y figure et concerne autre chose). Sans effet si le tag n'existe plus.
- Advancements `first_grave` / `recovered` / `engraved_key` : accordés par le nouveau `death/AdvancementHelper.award(ServerPlayer, String)` (appelé dans DeathHandler, GraveRecovery — propriétaire seulement —, GraveKeyItem.tryEngrave). L'ancien `Soulgrave.grantAdvancement` (doublon) est supprimé. Les advancements `death_compass` et `master_key` ne sont pas concernés (critères `inventory_changed`).
- Lang : 152 → 99 clés (en_us et fr_fr identiques, JSON valides). Supprimées : `itemGroup.soulgrave` (aucun onglet propre), `tooltip.soulgrave.*` et `message.soulgrave.*` non référencés (anciens noms en `_`), `command.soulgrave.*` (remplacés par `soulgrave.command.*`). Conservées sans référence Java : `item.*`/`block.*` (noms de registre implicites), `tag.item.*`, `enchantment.*` (+ `.desc`), `advancements.*` (référencées par les JSON), `gui.*`, `key.*`.

### Doutes restants / non traités
- `ClientReceivers.requestList()` n'est appelé nulle part (pas de touche ni d'écran) ; les clés `key.soulgrave.open_list` et `gui.soulgrave.*` sont donc inutilisées (conservées à la demande).
- `soulgrave.command.list.none` / `.list.header` reçoivent un argument de plus que le texte n'en utilise (inoffensif).
- `assets/minecraft/items/compass.json` / `death_compass.json` et le `background` de l'advancement `root` non vérifiables sans les assets du jeu.
- Rien n'a été compilé.

## Lot E (tests unitaires et GameTests)
Rien n'a été compilé ni exécuté. Tests purs : `src/test/java/fr/matheo/soulgrave/{death,config,item}`. GameTests : `src/gametest/`.
- `@GameTest` Fabric 26.2 **[source javadoc 0.155.2+26.2]** : `net.fabricmc.fabric.api.gametest.v1.GameTest`, éléments `structure` (défaut `fabric-gametest-api-v1:empty`), `maxTicks` (défaut 20), `padding`… ; méthode publique non statique avec UN paramètre `GameTestHelper`.
- `net.minecraft.gametest.framework.GameTestHelper` : paquet supposé (Mojang) ; méthodes utilisées : `getLevel()`, `absolutePos(BlockPos)`, `absoluteVec(Vec3)`, `makeMockServerPlayerInLevel()`, `runAfterDelay(long, Runnable)`, `succeed()`. Alternative si absentes : `helper.getLevel().getServer()` + création manuelle du joueur.
- Les échecs sont des `IllegalStateException` (pas `helper.fail/assertTrue`, dont la signature a changé plusieurs fois) : on suppose que le lanceur échoue le test sur toute exception non rattrapée. Dans `runAfterDelay`, l'exception doit aussi faire échouer le test (sinon : `helper.fail(Component)`).
- (voir « GameTests runtime » plus bas) `makeMockServerPlayerInLevel()` : suppose un `ServerPlayer` factice, ajouté au monde, en créatif ; on appelle `player.setGameMode(GameType.SURVIVAL)` (retour booléen supposé ignoré). Si le joueur n'est pas dans le monde, `kill` peut ne rien déclencher.
- Mort : `Entity#kill(ServerLevel)` (supposé ; alternative `hurtServer(level, damageSources().genericKill(), Float.MAX_VALUE)`). Vérifier que `ServerPlayer.die` appelle bien `dropAllDeathLoot` pour un joueur factice (donc le mixin).
- « Joueur réincarné » : `Entity#setUUID(UUID)` appelé après l'ajout au monde (l'index d'entités garde l'ancien UUID ; sans conséquence pour `GraveRecovery.recover`, qui ne cherche pas le joueur par UUID dans le monde).
- Clic droit : `player.gameMode.useItemOn(ServerPlayer, Level, ItemStack, InteractionHand, BlockHitResult)` (champ `gameMode` public supposé ; sinon `ServerPlayerGameMode` via `player.gameMode`/accesseur).
- keepInventory : `level.getGameRules().set(GameRules.KEEP_INVENTORY, boolean, MinecraftServer)` supposé (le contrat 26.x a changé : `GameRules#get` est confirmé par le lot A, pas `set`). Alternative : `level.getServer().getGameRules()` ou commande `/gamerule`.
- Modèle vide : on construit le sol dans le monde de test, hors des limites du modèle 1x1x1 ; les structures voisines peuvent être à moins de 12 blocs (rayon de sécurité niveau 5) : une tombe voisine pourrait fausser `latestGrave` (on passe par `DeathPointsData#latest`, donc non, mais la recherche de position peut choisir un bloc voisin). Si instable, augmenter `padding` de `@GameTest` (supposé : espace entre structures).
- `ServerLevel#getMinY()`, `Level#getFluidState`, `FluidTags.LAVA`, `BlockState#isFaceSturdy(BlockGetter, BlockPos, Direction)`, `ItemStack#is(Item)`, `Entity#getBoundingBox`, `ServerLevel#getEntitiesOfClass(Class, AABB)` : supposés inchangés.
- Tests purs : `net.minecraft.SharedConstants.tryDetectVersion()` et `net.minecraft.server.Bootstrap.bootStrap()` (seulement `KeyBindingTest`, car `KeyBinding` initialise des codecs/`DataComponentType` Minecraft) : noms de classes/paquets supposés. Si `Bootstrap` échoue sous JUnit, supprimer `KeyBindingTest` ou le basculer en GameTest.
- JUnit 5 : fourni par `fabric-loader-junit` (supposé, transitive) ; Gson et slf4j viennent du classpath Minecraft (supposé disponible à `testImplementation`, voir docs/TESTS.md).

## CI
- **Cause du NPE (GraveLevels)** : `current = defaults()` (l.25) s'exécutait dans `<clinit>` AVANT l'initialisation de `DEF`/`DEF_*` (déclarés l.131+) → `parse` lisait `DEF == null`. Corrigé : `current` déplacé après les tableaux. Autres classes auditées (SoulgraveConfig, ModRegistries, SoulKeep, KeyBinding…) : pas de cycle ni de lecture d'un static déclaré plus bas.
- `./gradlew build` lance déjà `runGameTest` (attaché à `check` par Loom/Fabric API, d'après le log) ; étape redondante `runGametest` (mauvais nom de tâche) retirée de build.yml. `test` (JUnit) fait aussi partie de `build`. Si `runGameTest` n'était plus attaché : ajouter `./gradlew runGameTest`.
- `makeMockServerPlayerInLevel()` (déprécié) remplacé par `helper.makeMockServerPlayer(GameType.SURVIVAL)` **[source /tmp/ref/p262.md, signature à vérifier]** ; `setGameMode` conservé. Vérifier que le joueur est bien ajouté au monde.

## GameTests runtime
- **Symptôme** : 8 GameTests sur 10 en échec, « aucun point de mort enregistré ». Le log ne contient aucun message de mort alors que « joined the game » (même canal) y est : `ServerPlayer.die` n'était jamais appelé, donc ni `dropAllDeathLoot`, ni le mixin, ni `DeathHandler`.
- **Cause (dans les tests, pas dans le mod)** : `ServerPlayer#isInvulnerableTo` renvoie vrai tant que `!connection.hasClientLoaded()` **[source : contexte du patch Paper de ServerPlayer.java, branche main ; non lu dans le jar 26.2]**, et `kill(level)` passe par `hurtServer`, qui s'arrête là. Le joueur factice n'a pas de client pour envoyer `ServerboundPlayerLoadedPacket`. Le délai de secours vaut 60 ticks (`tickClientLoadTimeout`) : attendre un ou quelques ticks ne suffirait pas, et les tests durent 40 ticks au maximum.
- **Correctif** : `GameTestSupport.survivalPlayerAbs` fait traiter `new ServerboundPlayerLoadedPacket()` par `player.connection` (chemin du vrai client). À vérifier à la compilation : paquet `net.minecraft.network.protocol.game`, constructeur sans argument, `handle(ServerGamePacketListener)` (vus en 1.21.5), `hasClientLoaded()` public.
- **Faux positif supprimé** : `keepInventoryPasDeTombe` passait parce que le joueur ne mourait pas. `kill()` vérifie maintenant `isDeadOrDying()`. Le 10e test, sans log de joueur, ne vient pas de `SoulgraveGameTests` (qui en contient 9).
- **Hypothèses écartées** : mixin non appliqué (`required` + `defaultRequire: 1` feraient planter le chargement) ; mode créatif (`setGameMode(SURVIVAL)`, et `generic_kill` ignore l'invulnérabilité du créatif) ; lecture trop tôt (toute la chaîne est synchrone).
- **Reste non prouvé** : aucun test n'avait encore atteint `DeathHandler` ; placement, écriture, récupération et expiration seront réellement exécutés pour la première fois au prochain CI.
- **Logs** : `DeathHandler` écrit en INFO « Mort reçue », « Collecte », puis « Tombe … écrite … point de mort enregistré » ou « Pas de tombe … : raison » (WARN si échec) ; l'emplacement brut est en DEBUG. En cas d'échec, les tests affichent mode, vie, client chargé, invulnérabilité, piles restantes et nombre de points de mort.

## Multi-version : données
- **Dossiers singuliers dès 1.21** (`recipe`, `loot_table`, `advancement`, `tags/item|block`) : confirmé pour `advancement` (wiki : 24w21a, 1.21) ; le reste vient du plan §3 (primer 1.21). Si 1.21.1 ignorait les recettes, tester avec `/reload` + `/recipe give`.
- **Recettes 1.21.1** : ingrédients `{"item":…}` ; `result` `{"id","count"}` supposé valide dès 1.20.5 (M). Format chaîne dès 1.21.2 (H, wiki 24w33a).
- **`advancement/root.json` background** : format sans `textures/`/`.png` dès 1.21.5 (H, wiki 25w04a). Base corrigée ; overlays 1.21.1/1.21.4 gardent l'ancien format. Rendu à vérifier visuellement (client).
- **`death_compass`** : (a) base `items/death_compass.json` commence à `compass_00` avec seuils k/32 ; le vanilla 1.21.4 commence (de mémoire, B) à `compass_16` pour 0.0 avec seuils au milieu (0.015625, 0.046875…). Si l'aiguille pointe de travers, aligner sur le vanilla. (b) 1.21.1 : overlay `angle` calculé selon ce mapping vanilla (B) et prédicat `angle` à enregistrer côté Java pour un item custom.
- **Tags item** : `#minecraft:enchantable/equippable`, `#minecraft:trimmable_armor` référencés dans `soul_bond_items` : existence en 1.21.1 à confirmer (M) ; une réf. inconnue fait échouer le chargement de CE tag seulement (log d'erreur), pas du pack.
- **Enchantements** : champs identiques entre 1.21.1 et 26.2 d'après mes connaissances (M, non lu dans un jar) ; `slots` `any|armor|feet|mainhand` valides en 1.21.1. `effects` vide partout → aucun composant d'effet à adapter.
- **Loot** `minecraft:random_chance` + `chance` flottant : accepté 1.21.1 → 26.x (M).
- **1.21.2/1.21.3** non couverts (pas d'`items/*.json` avant 1.21.4) ; 1.21.5–1.21.10 supposés = base (B).
- **Mécanisme overlay** : une suppression n'est pas possible par overlay (exclusion `items/**` pour 1.21.1 à faire côté `processResources`).

## Multi-version : build
- **Non compilé** : `settings.gradle.kts`, `stonecutter.gradle.kts`, `build.gradle.kts`, `gradle.properties` sont copiés de Kaldrith (Stonecutter 0.10.1, loom-back-compat 0.3, Loom 1.19-SNAPSHOT, Loader 0.20.1, Gradle 9.8.2) puis adaptés (Groovy → Kotlin DSL). Le 26.2 passait avant en Groovy avec Loom 1.17-SNAPSHOT / Loader 0.19.3 / Gradle 9.5.1 : ces trois versions changent pour 26.2 (réglage de Kaldrith) ; si 26.2 régresse, remettre `loomx.loom_version=1.17-SNAPSHOT` et `loader_version=0.19.3` dans `gradle.properties`, Gradle 9.5.1 dans la CI.
- `fabricApi { configureTests { createSourceSet = true … } }` en Kotlin DSL : suppose des propriétés assignables avec `=` (marche pour `Property<T>` et setters, Gradle 9). Kaldrith crée plutôt le sourceSet `gametest` + une run `gametest` à la main ; à imiter si `configureTests` ne résout pas. Pas de source de Loom lue ici.
- Stonecutter et `src/gametest` : on suppose (comme Kaldrith) que tous les sourceSets d'un nœud pointent vers `src/<set>` de la racine ; `processGametestResources` est le nom attendu de la tâche créée par `createSourceSet` (le filtre `minecraft` du gametest ne s'applique pas sinon → `~26.2` resterait sur 26.3/26.1.2).
- **Overlay (correctif CI « Entry … is a duplicate »)** : l'overlay n'est plus un srcDir de `main` mais un `from(overlayRoot)` de `processResources` (après la base) ; la base est filtrée par `sourceSets["main"].resources.exclude(Spec…)` (chemins de l'overlay + `assets/soulgrave/items/` pour 1.21.1) et `duplicatesStrategy = INCLUDE` sert de filet. Non compilé ; `Spec`/`FileTreeElement` supposés importés par défaut en Kotlin DSL.
- (ancien, remplacé) Overlay `versions/<mc>/src/main/resources` : on suppose que Stonecutter ne redéfinit pas les `srcDirs` après notre ajout et que `file` (FileCopyDetails) est le fichier source réel ; sinon l'exclusion « base remplacée par overlay » ne s'applique pas (symptôme : « Entry … is a duplicate »).
- `dependencies { "modImplementation"(…) }` sur 26.x : fourni par loom-back-compat (Kaldrith l'utilise partout) ; `loomx.applyMojangMappings()` no-op en 26.x. `collectJar` utilise `remapJar` en 1.21.x, `jar` en 26.x.
- Gradle en JDK 25 pour les nœuds 1.21.x (le plan évoquait JDK 21) : Kaldrith compile ainsi (`options.release = 21`), et Loom peut refuser un Gradle < 25 pour le nœud 26.2 toujours chargé ; `java: 21` de la matrice ne sert qu'à installer un JDK 21 supplémentaire.
- Versions Fabric API : 26.3 = 0.170.0+26.3 (plan, non revérifiée) ; 26.2 = 0.155.2 (ancien build) alors que Kaldrith utilise 0.161.1 ; 26.1.2 = 0.155.4 (Kaldrith, le plan cite 0.155.5). Loader min 0.16.0 pour 1.21.x : à ajuster si Fabric API 1.21.11 exige plus (il le déclare lui-même).
- `fabric-loader-junit:0.20.1` sur nœuds 1.21.x (tâche `test`) : non testé ; le source set `test` est compilé sur tous les nœuds (src/test peut exiger des `//? if`).
- Version de jar `1.0.0+<mc>` (changement vs `1.0.0` : nom du jar et champ `version` de `fabric.mod.json`).
- (retiré) `org.jetbrains:annotations` : n'est plus utilisé par `src/`.
- **Typage Kotlin (CI)** : les deux `filter(Transformer<String?, String> { it!!… })` (mixins.json, gametest fabric.mod.json) remplacent `Transformer<String, String>` (erreur de type). `runDir("../../run/…")` (lignes 55-56) laissé tel quel : identique à Kaldrith (lignes 50-51, qui compile). Non recompilé ici ; si le CI le signale encore comme déprécié, supprimer ces 2 lignes (cosmétiques).

## Multi-version : code
Détail, sources et confiance par API : `docs/MULTIVERSION_CODE.md`. Rien n'a été compilé avec le vrai jeu (seulement contre des ébauches écrites d'après les signatures lues).
- **Corrections au plan** : `dropAllDeathLoot` prend déjà un `ServerLevel` en 1.21.1 (mixin unique) ; `SavedDataType` en 1.21.5 confirmé ; trois ruptures 26.3 non listées : codecs de blocs supprimés, `PushReaction.BLOCK` → `IMMOVEABLE`, `lootTableReference` prend un `Holder`.
- **1.21.1, de mémoire** : `AbstractContainerMenu#removed` jette au sol les objets d'un joueur mort (contourné par `Players.closeMenu`) ; `BaseEntityBlock` invisible par défaut (contourné par `getRenderShape`). À confirmer en jeu.
- **1.21.1** : `ItemProperties.register` et `new CompassItemPropertyFunction(...)` accessibles (accès élargi par Fabric API pour la première ; constructeur public supposé pour la seconde).
- **26.1.2 et 26.3** : `GameTestHelper#makeMockServerPlayerInLevel` supposé présent (aucune suppression dans les guides de migration).
- **26.3** : `HolderLookup.Provider#getOrThrow(ResourceKey<LootTable>)` pendant `LootTableEvents.MODIFY` (vu dans le test de Fabric API 26.3).
- **Mise à jour d'un monde** : objets d'une tombe non convertis par Minecraft entre versions ; récupérer les tombes avant de changer de version (à mettre dans le README).
- **Stonecutter** : aucun commentaire `/* */` dans une branche conditionnelle active, pour éviter les commentaires imbriqués ; garder cette règle.

## Orientation et hitbox
Non compilé. Aucune condition Stonecutter ajoutée.
- `EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING` : en 1.21.1 le champ est un `DirectionProperty` (sous-type, de mémoire) ; classe supprimée en 1.21.2 (primer NeoForge 1.21.2).
- `rotate`, `mirror`, `getShape` en `protected`, `getStateForPlacement` en `public`, `Block.box`, `Shapes.or`, `Entity#getDirection` : de mémoire, sauf `mirror` / `Mirror#getRotation` lus dans le patch NeoForge 26.3 de `ChestBlock`.
- La tombe n'a plus de face supérieure pleine : une nouvelle tombe ne se pose plus sur une tombe, et la tablette de rappel (vérification activée) n'arrive plus juste au-dessus mais à côté.
- L'eau et la lave ne la remplacent pas tant que la forme occupe la boîte 16×16×16 (bloc « solide », de mémoire). Elle ne fait plus suffoquer. À vérifier en jeu.
- Boussole < 1.21.4 : déjà enregistrée dans `ClientCompat`. `ItemProperties.register` est bien élargi par Fabric API (branche 1.21.1, `fabric-transitive-access-wideners-v1.accesswidener`, lu) ; constructeur public de `CompassItemPropertyFunction` et `CompassTarget` : de mémoire.
