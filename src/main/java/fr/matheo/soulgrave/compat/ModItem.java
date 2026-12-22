package fr.matheo.soulgrave.compat;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
//? if <1.21.2 {
/*import net.minecraft.world.InteractionResultHolder;
*///?}
import net.minecraft.world.entity.Entity;
//? if >=1.21.5 {
import net.minecraft.world.entity.EquipmentSlot;
//?}
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
//? if >=1.21.5 {
import net.minecraft.world.item.component.TooltipDisplay;
//?}
import net.minecraft.world.level.Level;

/**
 * Base des objets interactifs du mod : les méthodes de {@link Item} dont la signature change selon la version sont
 * redéfinies ici une seule fois et renvoient vers des méthodes stables ({@code on...}).
 */
public abstract class ModItem extends Item {

    protected ModItem(Properties properties) {
        super(properties);
    }

    /** Clic droit dans le vide, des deux côtés (client et serveur). */
    protected abstract InteractionResult onUse(Level level, Player player, InteractionHand hand);

    /** Chaque tick passé dans un inventaire, côté serveur uniquement. */
    protected void onServerInventoryTick(ItemStack stack, ServerLevel level, Entity owner) {}

    /** Lignes ajoutées à l'infobulle. */
    protected void onTooltip(ItemStack stack, Consumer<Component> tooltip) {}

    //? if >=1.21.2 {
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return onUse(level, player, hand);
    }
    //?} else {
    /*@Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        InteractionResult result = onUse(level, player, hand);
        // Lu après l'action : c'est la pile réellement en main qui doit être renvoyée.
        return new InteractionResultHolder<>(result, player.getItemInHand(hand));
    }
    *///?}

    //? if >=1.21.5 {
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
        onServerInventoryTick(stack, level, owner);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        onTooltip(stack, tooltip);
    }
    //?} else {
    /*@Override
    public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
        if (level instanceof ServerLevel serverLevel) {
            onServerInventoryTick(stack, serverLevel, owner);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<Component> tooltip,
                                TooltipFlag flag) {
        onTooltip(stack, tooltip::add);
    }
    *///?}
}
