package fr.matheo.soulgrave.death;

import java.util.ArrayList;
import java.util.List;

import fr.matheo.soulgrave.Soulgrave;
import fr.matheo.soulgrave.block.GraveBlockEntity;
import fr.matheo.soulgrave.compat.Ids;
import fr.matheo.soulgrave.compat.Players;
import fr.matheo.soulgrave.death.data.DeathPointsData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Sortie du contenu d'une tombe. Invariant : le contenu est PRIS ({@link GraveBlockEntity#claim()}, une seule fois)
 * avant d'être donné. Une deuxième demande ne trouve rien (pas de duplication), et tout ce qui n'entre pas dans
 * l'inventaire tombe au sol (pas de perte).
 */
public final class GraveRecovery {

    private GraveRecovery() {}

    // ------------------------------------------------------------------ Récupération par un joueur

    /**
     * Donne le contenu au joueur et retire la tombe. Le contrôle d'accès est à la charge de l'appelant.
     *
     * @return faux si la tombe avait déjà été vidée
     */
    public static boolean recover(ServerPlayer p, GraveBlockEntity be) {
        if (!(be.getLevel() instanceof ServerLevel level) || be.isEmptied()) {
            return false;
        }
        BlockPos pos = be.getBlockPos();
        GraveContents contents = be.claim();
        remove(level, pos, be);

        boolean isOwner = p.getUUID().equals(be.owner());
        // Seul le propriétaire retrouve ses emplacements : un pilleur ne doit pas se retrouver équipé d'office.
        List<ItemStack> overflow = insert(p, contents.entries(), isOwner);
        for (ItemStack stack : overflow) {
            spawnItem(Players.level(p), p.position(), stack, Lifetime.EXTENDED);
        }
        if (contents.xp() > 0) {
            p.giveExperiencePoints(contents.xp());
        }

        p.sendSystemMessage(Component.translatable("message.soulgrave.grave_recovered"));
        if (contents.xp() > 0) {
            p.sendSystemMessage(Component.translatable("message.soulgrave.grave_recovered_xp", contents.xp()));
        }
        if (!overflow.isEmpty()) {
            p.sendSystemMessage(Component.translatable("message.soulgrave.grave_overflow"));
        }
        if (isOwner) {
            AdvancementHelper.award(p, "recovered");
        } else {
            notifyOwner(level, be, Component.translatable("message.soulgrave.grave_looted", p.getDisplayName()));
        }
        return true;
    }

    /**
     * Range des objets dans l'inventaire : d'abord à leur emplacement d'origine s'il est libre, puis où il y a
     * de la place. Renvoie ce qui n'est pas entré, à la charge de l'appelant.
     */
    static List<ItemStack> insert(ServerPlayer player, List<GraveContents.Entry> entries, boolean originalSlots) {
        Inventory inventory = player.getInventory();
        List<ItemStack> pending = new ArrayList<>();
        // Premier passage complet avant de combler les trous : un objet déplacé ne doit pas prendre la place d'un autre.
        for (GraveContents.Entry entry : entries) {
            int slot = entry.slot();
            ItemStack stack = entry.stack().copy();
            if (originalSlots && slot >= 0 && slot < inventory.getContainerSize() && inventory.getItem(slot).isEmpty()) {
                inventory.setItem(slot, stack);
            } else {
                pending.add(stack);
            }
        }
        List<ItemStack> overflow = new ArrayList<>();
        for (ItemStack stack : pending) {
            // En créatif, Inventory.add efface sans prévenir ce qui n'entre pas : on évite l'appel si c'est plein.
            if (!player.hasInfiniteMaterials() || inventory.getFreeSlot() >= 0) {
                inventory.add(stack);
            }
            if (!stack.isEmpty()) {
                overflow.add(stack);
            }
        }
        inventory.setChanged();
        return overflow;
    }

    // ------------------------------------------------------------------ Dépôt au sol

    /** Dépose tout le contenu au sol, une seule fois. Ne retire pas le bloc (voir {@link #remove}). */
    public static void dropAll(ServerLevel level, BlockPos pos, GraveBlockEntity be) {
        if (be.isEmptied()) {
            return;
        }
        GraveContents contents = be.claim();
        Vec3 center = Vec3.atCenterOf(pos);
        for (GraveContents.Entry entry : contents.entries()) {
            spawnItem(level, center, entry.stack().copy(), Lifetime.EXTENDED);
        }
        if (contents.xp() > 0) {
            ExperienceOrb.award(level, center, contents.xp());
        }
        markCollected(level, be);
    }

    /** Fin de vie de la tombe : contenu au sol, bloc retiré, propriétaire prévenu s'il est connecté. */
    public static void expire(ServerLevel level, BlockPos pos, GraveBlockEntity be) {
        dropAll(level, pos, be);
        remove(level, pos, be);
        notifyOwner(level, be, Component.translatable("message.soulgrave.grave_expired", pos.getX(), pos.getY(), pos.getZ()));
    }

    /** Retire le bloc et marque le point de mort comme récupéré. Le contenu doit déjà avoir été pris. */
    public static void remove(ServerLevel level, BlockPos pos, GraveBlockEntity be) {
        // Ne retire le bloc que si c'est toujours CETTE tombe.
        if (level.getBlockEntity(pos) == be) {
            level.removeBlock(pos, false);
        }
        markCollected(level, be);
    }

    /** Durée de vie des objets déposés au sol. */
    enum Lifetime {
        /** 10 minutes au lieu de 5. */
        EXTENDED,
        /** Ne disparaît jamais seul. */
        UNLIMITED
    }

    /** Fait apparaître un objet au sol ; un refus du monde est journalisé, jamais silencieux. */
    static void spawnItem(ServerLevel level, Vec3 at, ItemStack stack, Lifetime lifetime) {
        if (stack.isEmpty()) {
            return;
        }
        ItemEntity entity = new ItemEntity(level, at.x, at.y + 0.25, at.z, stack);
        entity.setDefaultPickUpDelay();
        if (lifetime == Lifetime.UNLIMITED) {
            entity.setUnlimitedLifetime();
        } else {
            entity.setExtendedLifetime();
        }
        if (!level.addFreshEntity(entity)) {
            Soulgrave.LOGGER.error("Objet non déposé en {} ({}) : {}", at, Ids.name(level.dimension()), stack);
        }
    }

    // ------------------------------------------------------------------ Suivi

    private static void markCollected(ServerLevel level, GraveBlockEntity be) {
        DeathPointsData.get(level.getServer()).markCollected(be.owner(), be.graveId());
    }

    private static void notifyOwner(ServerLevel level, GraveBlockEntity be, Component message) {
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(be.owner());
        if (owner != null) {
            owner.sendSystemMessage(message);
        }
    }
}
