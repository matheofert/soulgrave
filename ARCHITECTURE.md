# Soulgrave — contrat d'architecture (source de vérité pour tous les lots)

Cible : Minecraft 26.2, Java 25, mappings Mojang, Fabric Loom, Fabric API seule dépendance obligatoire.
modid = `soulgrave` — package racine = `fr.matheo.soulgrave` — dossier projet = `/home/claude/soulgrave`.
Aucun accès Maven dans l'environnement de travail : on ne peut PAS compiler. Toute API incertaine doit être
notée dans `docs/API_A_VERIFIER.md` (une ligne : classe/méthode, hypothèse, alternative possible).
Commentaires Javadoc et `//` en français. Un lot ne modifie QUE ses propres fichiers (voir propriété ci-dessous).

## Registres (IDs)
- Bloc `soulgrave:grave` (+ BlockEntityType `soulgrave:grave`), propriété d'état `level` (IntegerProperty 1..5).
- Items : `grave_key`, `master_key`, `death_compass`, `recall_tablet`, `soul_fragment` (+ BlockItem `grave`, non craftable).
- Enchantements (data-driven, `data/soulgrave/enchantment/*.json`) : `soul_bond`, `soul_siphon`, `shadow_step`, `curse_of_death`, `grave_pull`, `unguarded_grave`.
- Tags : `data/soulgrave/tags/enchantment/` (in_enchanting_table, tradeable, non_treasure, exclusive_set/soul_saving, curse), `data/soulgrave/tags/item/` (keys).
- Sons/particules : provisoires, ids `soulgrave:grave_ambient` (particule client), pas de son custom (réutiliser vanilla).

## Packages et propriété des fichiers
| Package | Lot | Contenu |
|---|---|---|
| racine (`Soulgrave.java`, `SoulgraveClient.java`, `ModRegistries.java`) + `build.gradle`, `gradle.properties`, `settings.gradle`, `fabric.mod.json`, `*.mixins.json` | **A** | init, registres |
| `block` | **A** | `GraveBlock`, `GraveBlockEntity`, `GraveLevelProperty` |
| `death` | **A** | `DeathHandler`, `GravePlacer` (choix de position — logique pure testable : `PlacementRules`), `GraveRecovery`, `GraveContents` (codec), `GraveApi` (point d'extension) |
| `config` | **B** | `SoulgraveConfig` (+ `ConfigLoader`), `LevelTable`/`GraveLevels` (progression), `levels.json` par défaut |
| `death/data` (sous-paquet) | **B** | `DeathPointsData` (SavedData : liste de points de mort par joueur, champ `version`), `DeathPoint` (record) |
| `command` | **B** | `/tombe liste`, `/tombe retour`, `/tombe admin ...` (niveau opérateur 2) |
| `network` | **B** | payloads typés : `GraveListPayload` (S2C), `GraveListRequestPayload` (C2S), `GravePreviewPayload` (S2C) + enregistrement |
| `item` | **C** | `GraveKeyItem`, `MasterKeyItem`, `DeathCompassItem`, `RecallTabletItem`, composants d'objets (`KeyBinding` record + DataComponentType), `MasterKeyAudit` (journal + cooldown, logique pure) |
| `enchant` | **D** | `ModEnchantmentEffects` (seulement si un composant d'effet custom est inévitable), classes d'aide `SoulBondHandler` |
| `data/`, `assets/` | **D** | tous JSON, langues `en_us`/`fr_fr`, assets provisoires dans `assets/soulgrave/` |
| `src/test`, `src/gametest` | **E** | tests unitaires purs + GameTests |
| `README.md`, `docs/` | **F** | README, décisions, API à vérifier |

## Interfaces entre lots (signatures À RESPECTER EXACTEMENT)

### Config (lot B) — `fr.matheo.soulgrave.config.SoulgraveConfig`
Singleton `SoulgraveConfig.get()`, rechargé via `SoulgraveConfig.load(Path)` ; valeurs bornées, jamais d'exception.
Champs publics en lecture (getters) : `int maxDeathPoints` (5, 1..50), `int protectionMinutes` (30, 0..10080, 0 = pas de protection),
`boolean protectionEnabled` (true), `int expirationMinutes` (0 = jamais), `boolean respectKeepInventory` (true),
`boolean createGraveWithKeepInventory` (false), `int levelRule` enum `LevelRule {SURVIVED_DEATHS, PLAYER_XP, PLAY_TIME}` (SURVIVED_DEATHS),
`boolean masterKeyEnabled` (true), `int masterKeyCooldownSeconds` (300, 0..86400), `boolean masterKeyAuditLog` (true),
`int recallCooldownSeconds` (600), `int recallXpLevelCost` (5), `boolean recallSafetyCheck` (true), `int searchRadiusBase` (4).
Ticks de protection comptés en ticks serveur actifs : `protectionMinutes * 1200`.

### Niveaux (lot B) — `fr.matheo.soulgrave.config.GraveLevels`
```java
public record LevelStats(int level, int protectionMinutes, int safetyRadius, int xpKeptPercent, int modSlots, String particle) {}
public final class GraveLevels {
    public static LevelStats stats(int level);                 // borné 1..5
    public static int levelFor(int survivedDeaths, int playerXpLevel, long playTimeTicks); // selon SoulgraveConfig.levelRule
    public static GraveLevels loadDefaults();                  // table JSON config/soulgrave_levels.json
}
```

### Points de mort (lot B) — `fr.matheo.soulgrave.death.data`
```java
public record DeathPoint(UUID graveId, UUID owner, ResourceKey<Level> dimension, BlockPos pos, long gameTime, int level, boolean collected) {}
public final class DeathPointsData extends SavedData {
    public static DeathPointsData get(MinecraftServer server);
    public void add(UUID owner, DeathPoint p);                 // applique maxDeathPoints (FIFO sur les plus anciens déjà récupérés d'abord)
    public List<DeathPoint> list(UUID owner);                  // plus récent en premier
    public Optional<DeathPoint> latest(UUID owner);            // dernier non récupéré
    public void markCollected(UUID owner, UUID graveId);
    public int survivedDeaths(UUID owner);                     // compteur persistant pour la progression
    public void incrementDeaths(UUID owner);
}
```

### Tombe (lot A) — `fr.matheo.soulgrave.block.GraveBlockEntity`
Champs persistés par codec (+ `int dataVersion = 1`) : `UUID graveId`, `UUID owner`, `String ownerName`, `List<ItemStack> items` (codec `ItemStack.OPTIONAL_CODEC`, composants inclus),
`int xp`, `long deathGameTime`, `ResourceKey<Level> dimension`, `int level`, `long protectedUntilTick` (temps de jeu serveur), `long expiresAtTick` (-1 = jamais), `boolean unguarded`.
Méthodes publiques utilisées par les autres lots :
```java
public boolean isProtectedAt(long gameTime);
public boolean canOpen(Player p, long gameTime);                          // propriétaire, ou après protection, ou clé valide (voir KeyAccess)
public UUID graveId(); public UUID owner();
public List<ItemStack> viewItems();                                       // copie en lecture seule pour l'aperçu
```
`GraveRecovery.recover(ServerPlayer p, GraveBlockEntity be)` : atomique (vérifie `be` pas déjà vidée via un drapeau `claimed`, vide la liste AVANT de donner), jamais de perte (surplus au sol).
`GraveRecovery.dropAll(ServerLevel, BlockPos, GraveBlockEntity)` : dépose tout au sol (expiration, casse autorisée).

### Accès par clé (lot C fournit, lot A appelle) — `fr.matheo.soulgrave.item.KeyAccess`
```java
public final class KeyAccess {
    /** true si le joueur tient (main ou main secondaire) une clé valide pour cette tombe ; ne consomme rien. */
    public static boolean hasValidKey(Player player, UUID graveId, UUID graveOwner, BlockPos pos, long gameTime);
    /** true si c'est une clé spéciale utilisable (config activée + cooldown OK) ; enregistre le journal et le cooldown. */
    public static boolean tryUseMasterKey(ServerPlayer player, GraveBlockEntity be, long gameTime);
}
```
Composant d'objet `soulgrave:key_binding` : `record KeyBinding(Optional<UUID> boundOwner, Optional<UUID> graveId, Optional<GlobalPos> pos)` (codec + StreamCodec).

### Extension compat mods (lot A) — `fr.matheo.soulgrave.death.GraveApi`
```java
public interface ExtraInventoryProvider { List<ItemStack> collect(ServerPlayer p); void clear(ServerPlayer p); }
public final class GraveApi { public static void register(ExtraInventoryProvider provider); }
```
Collecte : inventaire + armure + main secondaire + providers. Seuls les objets "liés à l'âme" (enchant `soul_bond`, géré par lot D via tag `soulgrave:soul_bond_items`... voir ci-dessous) sont exclus.

### Enchantements (lot D) — données + contrat de lecture côté Java (lot A)
`DeathHandler` (A) lit les enchantements par `Holder<Enchantment>` obtenu avec `ResourceKey.create(Registries.ENCHANTMENT, id("soul_bond"))` via le registre dynamique du serveur, niveau par `EnchantmentHelper.getItemEnchantmentLevel(holder, stack)`.
- `soul_bond` : lot A garde ces objets sur le joueur (restitués au respawn via copie dans `ServerPlayerEvents.COPY_FROM`), durabilité conservée avec probabilité `[0.25, 0.5, 0.75, 1.0]` selon le niveau (1..4).
- `soul_siphon` : lot A calcule `xpKeptPercent += 10 * niveau_total_armure` (max +30), l'XP supplémentaire est rendue au respawn.
- `shadow_step` : lot A applique, au respawn, `INVISIBILITY` 100 ticks * niveau et `SPEED` niveau-1 pendant 200 ticks.
- `curse_of_death` : lot A ignore `soul_bond` sur cet objet (il va toujours dans la tombe).
- `grave_pull` / `unguarded_grave` : lot A lit `grave_pull` (niveau>0 sur l'objet tenu : clic droit "attire" via le lot C → ignoré en v1, simplement données) et `unguarded_grave` (une pièce équipée avec l'enchant ⇒ `be.unguarded = true`, protection 0).
Le lot D écrit les JSON pour ces six enchantements avec `exclusive_set` (soul_bond ⊥ curse_of_death), `supported_items`, `weight`, `anvil_cost`, `slots`, et tags d'enchantement.

### Réseau (lot B) — chaîne `fr.matheo.soulgrave.network.ModNetwork`
`ModNetwork.registerPayloads()` (appelé par lot A dans `onInitialize`) ; `ModNetwork.sendList(ServerPlayer)` ; `ModNetwork.sendPreview(ServerPlayer, GraveBlockEntity)`.
Le client (lot A, `SoulgraveClient`) enregistre les receveurs en appelant `fr.matheo.soulgrave.network.client.ClientReceivers.register()` (lot B).

### Ordre d'initialisation (lot A, `Soulgrave.onInitialize`)
`SoulgraveConfig.load(...)` → `ModRegistries.register()` → `ModNetwork.registerPayloads()` → `DeathHandler.register()` → `ModCommands.register()` (lot B, `fr.matheo.soulgrave.command.ModCommands`) → événements (copy_from, join, tick de protection par ScheduledTick).

## Règles de robustesse (tous lots)
1. Écrire la tombe (BlockEntity + `setChanged`) AVANT de vider l'inventaire du joueur ; si le placement échoue ⇒ ne rien vider, drop au sol en dernier recours.
2. Pas de tick par tombe : expiration via `level.scheduleTick` ou vérification à l'interaction/chargement du chunk.
3. Toute décision côté serveur ; le client ne fait qu'afficher.
4. Compat : champ `dataVersion`/`version` dans chaque donnée persistée.
5. Config invalide ⇒ valeurs par défaut + `LOGGER.warn`, jamais de crash.
