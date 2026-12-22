package fr.matheo.soulgrave.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
//? if <1.21.2 {
/*import net.minecraft.world.ItemInteractionResult;
*///?}
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
//? if <26.1 {
/*import net.minecraft.world.level.block.RenderShape;
*///?}
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Base d'un bloc dont les données sont dans un {@link StoredBlockEntity}. */
public abstract class StoredBlock extends BaseEntityBlock {

    protected StoredBlock(Properties properties) {
        super(properties);
    }

    /**
     * Clic droit avec un objet : vrai pour laisser agir l'objet (le bloc ne réagit pas), faux pour que le bloc réagisse
     * comme à main nue ({@code useWithoutItem}).
     */
    protected abstract boolean letItemAct(ItemStack stack, Level level, BlockPos pos, Player player);

    //? if >=1.21.2 {
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        return letItemAct(stack, level, pos, player) ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }
    //?} else {
    /*@Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        return letItemAct(stack, level, pos, player) ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    *///?}

    // Avant 1.21.5, BlockEntity#preRemoveSideEffects n'existe pas : c'est le bloc qui prévient ses données, avant que
    // super.onRemove ne les supprime. Un simple changement d'état du même bloc ne compte pas comme un retrait.
    //? if <1.21.5 {
    /*@Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof StoredBlockEntity stored) {
            stored.beforeRemoval(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
    *///?}

    // Anciennes versions : BaseEntityBlock est invisible par défaut (1.21.1). Sans effet là où MODEL est déjà le défaut.
    //? if <26.1 {
    /*@Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
    *///?}
}
