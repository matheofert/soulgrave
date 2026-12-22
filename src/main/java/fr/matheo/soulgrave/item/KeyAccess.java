package fr.matheo.soulgrave.item;

import java.util.UUID;

import fr.matheo.soulgrave.block.GraveBlockEntity;
import fr.matheo.soulgrave.compat.Ids;
import fr.matheo.soulgrave.compat.Players;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Accès par clé — fourni par le lot C, appelé par le lot A (signatures du contrat ARCHITECTURE.md).
 * <p>
 * Rappel de conception : la clé n'est JAMAIS indispensable. Le propriétaire ouvre sa tombe sans clé
 * (règle de {@code GraveBlockEntity.canOpen}, lot A) ; la clé sert à déléguer l'accès (coéquipier, coffre
 * d'urgence) et reste utilisable pendant la période de protection.
 */
public final class KeyAccess {

    private KeyAccess() {}

    /**
     * true si le joueur tient (main principale ou secondaire) une clé de tombe valide pour cette tombe.
     * Ne consomme rien. La clé spéciale n'est PAS comptée ici (voir {@link #tryUseMasterKey}).
     */
    public static boolean hasValidKey(Player player, UUID graveId, UUID graveOwner, BlockPos pos, long gameTime) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.isEmpty() || !(stack.getItem() instanceof GraveKeyItem)) {
                continue;
            }
            KeyBinding binding = stack.get(KeyBinding.TYPE);
            if (binding != null && binding.opens(graveId, graveOwner, pos)) {
                return true;
            }
        }
        return false;
    }

    /**
     * true si le joueur tient une clé spéciale utilisable : config activée + cooldown écoulé.
     * Effets de bord (uniquement si true) : démarre le cooldown et écrit le journal serveur.
     * À appeler UNIQUEMENT au moment de l'ouverture effective (pas pour un simple test d'affichage),
     * sinon le cooldown serait consommé pour rien.
     */
    public static boolean tryUseMasterKey(ServerPlayer player, GraveBlockEntity be, long gameTime) {
        if (!holdsMasterKey(player)) {
            return false;
        }
        MasterKeyAudit.Decision decision = MasterKeyAudit.INSTANCE.check(
                player.getUUID(), gameTime, ItemConfig.masterKeyEnabled(), ItemConfig.masterKeyCooldownSeconds());
        if (!decision.allowed()) {
            if (decision.reason() == MasterKeyAudit.Reason.COOLDOWN) {
                long seconds = (decision.remainingTicks() + 19L) / 20L;
                Players.overlay(player, Component.translatable("message.soulgrave.master_key.cooldown", seconds));
            } else {
                Players.overlay(player, Component.translatable("message.soulgrave.master_key.disabled"));
            }
            return false;
        }
        if (ItemConfig.masterKeyAuditLog()) {
            BlockPos p = be.getBlockPos();
            MasterKeyAudit.log(MasterKeyAudit.formatEntry(
                    Players.name(player), player.getUUID(), be.graveId(), be.owner(),
                    Ids.name(player.level().dimension()), p.getX(), p.getY(), p.getZ()));
        }
        return true;
    }

    /** Le joueur tient-il une clé spéciale dans l'une de ses mains ? */
    private static boolean holdsMasterKey(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).getItem() instanceof MasterKeyItem) {
                return true;
            }
        }
        return false;
    }
}
