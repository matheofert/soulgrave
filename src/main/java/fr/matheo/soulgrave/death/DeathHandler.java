package fr.matheo.soulgrave.death;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import fr.matheo.soulgrave.ModRegistries;
import fr.matheo.soulgrave.Soulgrave;
import fr.matheo.soulgrave.block.GraveBlock;
import fr.matheo.soulgrave.block.GraveBlockEntity;
import fr.matheo.soulgrave.block.GraveLevelProperty;
import fr.matheo.soulgrave.compat.Ids;
import fr.matheo.soulgrave.compat.Players;
import fr.matheo.soulgrave.compat.Worlds;
import fr.matheo.soulgrave.config.GraveLevels;
import fr.matheo.soulgrave.config.LevelStats;
import fr.matheo.soulgrave.config.SoulgraveConfig;
import fr.matheo.soulgrave.death.data.DeathPoint;
import fr.matheo.soulgrave.death.data.DeathPointsData;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * De la mort à la réapparition.
 * <p>
 * Ordre imposé : (1) photographier l'inventaire, (2) poser et remplir la tombe, (3) seulement ensuite vider le joueur.
 * Un échec avant l'étape 3 laisse l'inventaire intact et le comportement vanilla prend le relais (objets au sol).
 */
public final class DeathHandler {
    private static final ResourceKey<Enchantment> SOUL_BOND = enchantment("soul_bond");
    private static final ResourceKey<Enchantment> SOUL_SIPHON = enchantment("soul_siphon");
    private static final ResourceKey<Enchantment> SHADOW_STEP = enchantment("shadow_step");
    private static final ResourceKey<Enchantment> CURSE_OF_DEATH = enchantment("curse_of_death");
    private static final ResourceKey<Enchantment> UNGUARDED_GRAVE = enchantment("unguarded_grave");

    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static final int INVISIBILITY_TICKS_PER_LEVEL = 100;
    private static final int SPEED_TICKS = 200;

    private DeathHandler() {}

    /** Branche la réapparition. La mort elle-même arrive par le mixin {@code LivingEntityDeathLootMixin}. */
    public static void register() {
        SoulKeep.register();
        ServerPlayerEvents.COPY_FROM.register(DeathHandler::onCopyFrom);
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> releaseSoulKeep(newPlayer));
        // Rattrapage : réserve restée attachée à un joueur bien vivant (ex. ressuscité par un autre mod).
        Players.onJoin(player -> {
            if (player.isAlive()) {
                releaseSoulKeep(player);
            }
        });
    }

    // ------------------------------------------------------------------ Mort

    /** Appelé juste avant que Minecraft n'éparpille l'inventaire et l'XP. Ne lève jamais d'exception. */
    public static void onPlayerDeathLoot(ServerPlayer player, ServerLevel level) {
        try {
            handleDeath(player, level);
        } catch (RuntimeException e) {
            Soulgrave.LOGGER.error("[Soulgrave] Tombe impossible pour {} : ce qui reste dans l'inventaire suit les règles vanilla.",
                    player.getUUID(), e);
        }
    }

    private static void handleDeath(ServerPlayer player, ServerLevel level) {
        SoulgraveConfig config = SoulgraveConfig.get();
        RegistryAccess registries = level.registryAccess();
        boolean keepInventory = Worlds.keepInventory(level);
        int shadowStep = highestArmorLevel(player, registries, SHADOW_STEP);
        String name = Players.name(player);
        Soulgrave.LOGGER.info("[Soulgrave] Mort reçue : {} (mode {}, keepInventory={}) en {} ({}).", name,
                player.gameMode.getGameModeForPlayer(), keepInventory, player.blockPosition(),
                Ids.name(level.dimension()));

        if (keepInventory && config.respectKeepInventory() && !config.createGraveWithKeepInventory()) {
            storeSoulKeep(player, new SoulKeep(List.of(), 0, shadowStep));
            Soulgrave.LOGGER.info("[Soulgrave] Pas de tombe pour {} : keepInventory actif et respecté par la config.", name);
            return;
        }

        // Remet dans l'inventaire l'objet tenu par le curseur et la grille de craft : ils seraient oubliés sinon.
        // (doCloseContainer et non closeContainer : ce dernier fermerait aussi l'écran de mort du client.)
        Players.closeMenu(player);

        Snapshot snapshot = snapshot(player, registries, keepInventory);
        DeathPointsData points = DeathPointsData.get(level.getServer());
        int graveLevel = levelFor(player, points);
        LevelStats stats = GraveLevels.stats(graveLevel);

        int totalXp = GraveRules.totalXp(player.experienceLevel, player.experienceProgress);
        int graveXp = GraveRules.graveXp(totalXp, stats.xpKeptPercent());
        int siphonXp = GraveRules.siphonXp(totalXp, stats.xpKeptPercent(),
                GraveRules.siphonBonusPercent(totalArmorLevel(player, registries, SOUL_SIPHON)));

        // Objets de mods : la capacité dépend du niveau ; le surplus sera posé à côté de la tombe.
        int capacity = Math.min(snapshot.extras.size(), Math.max(0, stats.modSlots()));
        List<GraveContents.Entry> entries = new ArrayList<>(snapshot.graveItems);
        for (ItemStack stack : snapshot.extras.subList(0, capacity)) {
            entries.add(new GraveContents.Entry(GraveContents.NO_SLOT, stack));
        }
        List<ItemStack> surplus = snapshot.extras.subList(capacity, snapshot.extras.size());

        GraveContents contents = new GraveContents(entries, graveXp);
        Soulgrave.LOGGER.info("[Soulgrave] Collecte pour {} : {} pile(s) et {} XP pour la tombe, {} pile(s) liée(s) à l'âme, "
                + "{} en surplus.", name, entries.size(), graveXp, snapshot.soulItems.size(), surplus.size());
        if (contents.isEmpty() && surplus.isEmpty()) {
            // Rien à enterrer (mort à répétition, par exemple) : pas de tombe vide.
            storeSoulKeep(player, new SoulKeep(snapshot.soulItems, siphonXp, shadowStep));
            clearPlayer(player, snapshot, siphonXp > 0);
            Soulgrave.LOGGER.info("[Soulgrave] Pas de tombe pour {} : rien à enterrer.", name);
            return;
        }

        long now = level.getGameTime();
        boolean unguarded = totalArmorLevel(player, registries, UNGUARDED_GRAVE) > 0;
        UUID graveId = UUID.randomUUID();
        Optional<GravePlacer.Placement> placement = GravePlacer.find(player, level, stats.safetyRadius());
        Soulgrave.LOGGER.debug("[Soulgrave] Emplacement trouvé pour {} : {}", name, placement);
        GraveBlockEntity grave = placement
                .map(p -> placeGrave(p, player, graveId, contents, level, graveLevel, stats, now, unguarded))
                .orElse(null);
        if (grave == null) {
            // Dernier recours : on ne vide que ce qui est mis en réserve, Minecraft dépose le reste au sol.
            Soulgrave.LOGGER.warn("[Soulgrave] Pas de tombe pour {} ({}) : {}. Objets laissés aux règles vanilla.", name,
                    player.getUUID(), placement.isEmpty() ? "aucun emplacement valide" : "écriture de la tombe échouée");
            snapshot.graveSlots.clear();
            // Les inventaires de mods ne sont pas vidés : leurs objets liés ne doivent donc pas être mis en réserve.
            snapshot.collected.clear();
            snapshot.soulItems.removeIf(entry -> entry.slot() == GraveContents.NO_SLOT);
            storeSoulKeep(player, new SoulKeep(snapshot.soulItems, 0, shadowStep));
            clearPlayer(player, snapshot, false);
            player.sendSystemMessage(Component.translatable("message.soulgrave.items_dropped"));
            return;
        }

        // À partir d'ici tout est en sûreté dans la tombe ou dans la réserve : on peut vider le joueur.
        storeSoulKeep(player, new SoulKeep(snapshot.soulItems, siphonXp, shadowStep));
        clearPlayer(player, snapshot, true);

        ServerLevel graveWorld = placement.get().level();
        BlockPos pos = placement.get().pos();
        for (ItemStack stack : surplus) {
            GraveRecovery.spawnItem(graveWorld, Vec3.atCenterOf(pos.above()), stack, GraveRecovery.Lifetime.UNLIMITED);
        }

        points.add(player.getUUID(), new DeathPoint(graveId, player.getUUID(), graveWorld.dimension(), pos, now, graveLevel, false));
        points.incrementDeaths(player.getUUID());
        Soulgrave.LOGGER.info("[Soulgrave] Tombe {} écrite pour {} en {} ({}){}, point de mort enregistré ({} au total).",
                graveId, name, pos, Ids.name(graveWorld.dimension()), placement.get().fallback() ? " [repli]" : "",
                points.list(player.getUUID()).size());
        announce(player, placement.get(), graveLevel, levelFor(player, points));
        AdvancementHelper.award(player, "first_grave");
    }

    /** Pose le bloc et écrit son contenu. Renvoie null, sans laisser de trace, si quelque chose échoue. */
    private static GraveBlockEntity placeGrave(GravePlacer.Placement placement, ServerPlayer player, UUID graveId,
                                               GraveContents contents, ServerLevel deathLevel, int graveLevel,
                                               LevelStats stats, long now, boolean unguarded) {
        ServerLevel level = placement.level();
        BlockPos pos = placement.pos();
        BlockState state = ModRegistries.GRAVE_BLOCK.defaultBlockState()
                .setValue(GraveLevelProperty.LEVEL, GraveLevelProperty.clamp(graveLevel))
                // La face avant regarde le joueur tel qu'il était tourné au moment de la mort.
                .setValue(GraveBlock.FACING, player.getDirection().getOpposite());
        GraveBlockEntity grave = null;
        try {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            if (!(level.getBlockEntity(pos) instanceof GraveBlockEntity created)) {
                Soulgrave.LOGGER.error("[Soulgrave] Tombe refusée par le monde en {} ({}).", pos, Ids.name(level.dimension()));
                return null;
            }
            grave = created;
            SoulgraveConfig config = SoulgraveConfig.get();
            long protection = GraveRules.protectionTicks(stats.protectionMinutes(), config.protectionMinutes(),
                    config.protectionEnabled(), unguarded);
            grave.initialize(graveId, player.getUUID(), Players.name(player), contents, now,
                    deathLevel.dimension(), graveLevel, now + protection,
                    GraveRules.expiresAt(now, config.expirationMinutes()), unguarded);
            GraveBlock.scheduleExpiration(level, pos, grave);
            return grave;
        } catch (RuntimeException e) {
            Soulgrave.LOGGER.error("[Soulgrave] Échec d'écriture de la tombe en {}.", pos, e);
            if (grave != null) {
                // L'inventaire est encore plein : on jette la copie, sinon tout existerait en double.
                grave.claim();
                level.removeBlock(pos, false);
            }
            return null;
        }
    }

    private static void announce(ServerPlayer player, GravePlacer.Placement placement, int graveLevel, int nextLevel) {
        BlockPos pos = placement.pos();
        if (placement.fallback()) {
            player.sendSystemMessage(Component.translatable("message.soulgrave.grave_fallback"));
        }
        player.sendSystemMessage(Component.translatable("message.soulgrave.grave_created",
                pos.getX(), pos.getY(), pos.getZ(), Ids.name(placement.level().dimension())));
        if (nextLevel > graveLevel) {
            player.sendSystemMessage(Component.translatable("message.soulgrave.level_up", nextLevel));
        }
    }

    // ------------------------------------------------------------------ Inventaire

    /** Photographie de ce que le joueur transporte ; toutes les piles sont des copies. */
    private static final class Snapshot {
        private final List<GraveContents.Entry> graveItems = new ArrayList<>();
        private final List<GraveContents.Entry> soulItems = new ArrayList<>();
        /** Emplacements à vider une fois la tombe écrite. */
        private final List<Integer> graveSlots = new ArrayList<>();
        /** Emplacements à vider une fois la réserve d'âme écrite. */
        private final List<Integer> soulSlots = new ArrayList<>();
        private final List<ItemStack> extras = new ArrayList<>();
        private List<GraveApi.Collected> collected = new ArrayList<>();
    }

    private static Snapshot snapshot(ServerPlayer player, RegistryAccess registries, boolean keepInventory) {
        Snapshot out = new Snapshot();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            // Malédiction de disparition (vanilla) : laissée en place, Minecraft détruit l'objet comme prévu.
            if (stack.isEmpty() || EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                continue;
            }
            int bond = soulBondLevel(registries, stack);
            if (bond <= 0) {
                out.graveItems.add(new GraveContents.Entry(slot, stack.copy()));
                out.graveSlots.add(slot);
            } else if (!keepInventory) {
                out.soulItems.add(new GraveContents.Entry(slot, wornBySoulBond(player, stack.copy(), bond)));
                out.soulSlots.add(slot);
            }
            // Avec keepInventory, un objet lié reste simplement dans l'inventaire : Minecraft le conserve déjà.
        }

        out.collected = GraveApi.collectAll(player);
        for (GraveApi.Collected collected : out.collected) {
            for (ItemStack stack : collected.stacks()) {
                int bond = soulBondLevel(registries, stack);
                if (bond > 0) {
                    out.soulItems.add(new GraveContents.Entry(GraveContents.NO_SLOT, wornBySoulBond(player, stack, bond)));
                } else {
                    out.extras.add(stack);
                }
            }
        }
        return out;
    }

    /** Applique l'usure due au Lien d'âme quand le tirage de conservation échoue. */
    private static ItemStack wornBySoulBond(ServerPlayer player, ItemStack stack, int bond) {
        if (stack.isDamageableItem() && !GraveRules.keepsDurability(bond, player.getRandom().nextDouble())) {
            stack.setDamageValue(GraveRules.damageAfterLoss(stack.getDamageValue(), stack.getMaxDamage()));
        }
        return stack;
    }

    /** Vide ce qui a été mis en sûreté. Avec l'XP à zéro, Minecraft ne lâche aucune orbe. */
    private static void clearPlayer(ServerPlayer player, Snapshot snapshot, boolean clearXp) {
        Inventory inventory = player.getInventory();
        for (int slot : snapshot.graveSlots) {
            inventory.setItem(slot, ItemStack.EMPTY);
        }
        for (int slot : snapshot.soulSlots) {
            inventory.setItem(slot, ItemStack.EMPTY);
        }
        GraveApi.clearAll(player, snapshot.collected);
        if (clearXp) {
            player.experienceLevel = 0;
            player.experienceProgress = 0f;
            player.totalExperience = 0;
        }
    }

    // ------------------------------------------------------------------ Réapparition

    private static void storeSoulKeep(ServerPlayer player, SoulKeep keep) {
        SoulKeep merged = keep.mergedWith(player.getAttached(SoulKeep.TYPE));
        if (!merged.isEmpty()) {
            player.setAttached(SoulKeep.TYPE, merged);
        }
    }

    /**
     * Nouveau corps du joueur : les objets liés reprennent leur place. Ce qui n'entre pas reste en réserve et sera
     * posé au sol dans {@link #releaseSoulKeep}, quand le joueur sera réellement dans le monde.
     */
    private static void onCopyFrom(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean alive) {
        SoulKeep keep = oldPlayer.removeAttached(SoulKeep.TYPE);
        if (keep == null || keep.isEmpty()) {
            return;
        }
        List<ItemStack> overflow = GraveRecovery.insert(newPlayer, keep.items(), true);
        List<GraveContents.Entry> remaining = new ArrayList<>();
        for (ItemStack stack : overflow) {
            remaining.add(new GraveContents.Entry(GraveContents.NO_SLOT, stack));
        }
        int restored = keep.items().size() - remaining.size();
        SoulKeep rest = keep.withItems(remaining);
        newPlayer.setAttached(SoulKeep.TYPE, rest.isEmpty() ? null : rest);
        if (restored > 0) {
            Soulgrave.LOGGER.debug("{} objets liés rendus à {}", restored, newPlayer.getUUID());
        }
    }

    /** Rend tout ce qui reste en réserve : objets, XP du Siphon, effets de Pas d'ombre. */
    private static void releaseSoulKeep(ServerPlayer player) {
        SoulKeep keep = player.removeAttached(SoulKeep.TYPE);
        if (keep == null || keep.isEmpty()) {
            return;
        }
        for (ItemStack stack : GraveRecovery.insert(player, keep.items(), true)) {
            GraveRecovery.spawnItem(Players.level(player), player.position(), stack, GraveRecovery.Lifetime.EXTENDED);
        }
        if (keep.xp() > 0) {
            player.giveExperiencePoints(keep.xp());
            player.sendSystemMessage(Component.translatable("message.soulgrave.soul_siphon_xp", keep.xp()));
        }
        if (keep.shadowStep() > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, INVISIBILITY_TICKS_PER_LEVEL * keep.shadowStep()));
            player.addEffect(new MobEffectInstance(Players.speedEffect(), SPEED_TICKS, keep.shadowStep() - 1));
        }
    }

    // ------------------------------------------------------------------ Niveaux et enchantements

    private static int levelFor(ServerPlayer player, DeathPointsData points) {
        long playTime = player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
        return GraveLevels.levelFor(points.survivedDeaths(player.getUUID()), player.experienceLevel, playTime);
    }

    /** Niveau de Lien d'âme utilisable : 0 si l'objet porte la Malédiction de la mort. */
    private static int soulBondLevel(RegistryAccess registries, ItemStack stack) {
        int bond = enchantmentLevel(registries, SOUL_BOND, stack);
        return GraveRules.isSoulBound(bond, enchantmentLevel(registries, CURSE_OF_DEATH, stack)) ? bond : 0;
    }

    private static int totalArmorLevel(ServerPlayer player, RegistryAccess registries, ResourceKey<Enchantment> key) {
        int total = 0;
        for (EquipmentSlot slot : ARMOR) {
            total += enchantmentLevel(registries, key, player.getItemBySlot(slot));
        }
        return total;
    }

    private static int highestArmorLevel(ServerPlayer player, RegistryAccess registries, ResourceKey<Enchantment> key) {
        int highest = 0;
        for (EquipmentSlot slot : ARMOR) {
            highest = Math.max(highest, enchantmentLevel(registries, key, player.getItemBySlot(slot)));
        }
        return highest;
    }

    /** Niveau d'un enchantement de datapack ; 0 si un datapack l'a retiré. */
    private static int enchantmentLevel(RegistryAccess registries, ResourceKey<Enchantment> key, ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        Optional<Holder.Reference<Enchantment>> holder = registries.lookupOrThrow(Registries.ENCHANTMENT).get(key);
        return holder.map(h -> EnchantmentHelper.getItemEnchantmentLevel(h, stack)).orElse(0);
    }

    private static ResourceKey<Enchantment> enchantment(String name) {
        return Ids.key(Registries.ENCHANTMENT, name);
    }
}
