package fr.matheo.soulgrave.block;

import fr.matheo.soulgrave.item.KeyBinding;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Interactions que les méthodes du bloc ne peuvent pas intercepter seules. */
public final class GraveInteractions {

    private GraveInteractions() {}

    public static void register() {
        UseBlockCallback.EVENT.register(GraveInteractions::onUseBlock);
        PlayerBlockBreakEvents.BEFORE.register(GraveInteractions::beforeBreak);
    }

    /**
     * Accroupi + clic droit = aperçu. Passe par un événement car, lorsqu'un joueur accroupi tient un objet,
     * Minecraft saute l'interaction du bloc (et poserait un bloc contre la tombe).
     */
    private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        if (hand != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive() || player.isSpectator()
                || !(level.getBlockState(pos).getBlock() instanceof GraveBlock)) {
            return InteractionResult.PASS;
        }
        // Accroupi avec une clé de tombe : c'est le geste de gravure, géré par l'objet.
        if (player.getItemInHand(hand).get(KeyBinding.TYPE) != null) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer
                && serverLevel.mayInteract(player, pos)
                && level.getBlockEntity(pos) instanceof GraveBlockEntity grave) {
            GraveBlock.preview(serverPlayer, serverLevel, grave);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * En survie le bloc est déjà indestructible. En créatif, seuls les opérateurs peuvent casser une tombe ;
     * son contenu tombe alors au sol ({@link GraveBlockEntity#preRemoveSideEffects}).
     */
    private static boolean beforeBreak(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity) {
        if (!(state.getBlock() instanceof GraveBlock)) {
            return true;
        }
        if (player.isCreative() && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            return true;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatable("message.soulgrave.grave_unbreakable"));
        }
        return false;
    }
}
