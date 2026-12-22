package fr.matheo.soulgrave.item;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import fr.matheo.soulgrave.block.GraveBlockEntity;
import fr.matheo.soulgrave.death.AdvancementHelper;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Clé de tombe, gravable.
 * <ul>
 *   <li>Clic droit sur SA PROPRE tombe : la clé est liée à cette tombe précise (graveId + position + dimension).</li>
 *   <li>Clic droit dans le vide : la clé (vierge) est liée à son propriétaire → ouvre toutes ses tombes.</li>
 * </ul>
 * Une clé déjà gravée par quelqu'un d'autre ne peut pas être regravée (anti-vol de clé). L'ouverture elle-même est
 * décidée par {@link KeyAccess#hasValidKey} (appelé par le lot A) : la clé fonctionne même pendant la protection.
 * <p>
 * DÉPENDANCE lot A : pour que {@link #useOn} soit atteint, {@code GraveBlock.useItemOn} doit renvoyer
 * {@code InteractionResult.PASS} (ou appeler {@link #tryEngrave}) quand l'objet tenu est une {@link GraveKeyItem}
 * et que le joueur est le propriétaire ; sinon le clic déclenche la récupération et la gravure n'a jamais lieu.
 */
public class GraveKeyItem extends Item {

    public GraveKeyItem(Properties properties) {
        super(properties);
    }

    /** Clic droit sur un bloc : grave la clé si c'est la tombe du joueur. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        BlockEntity be = level.getBlockEntity(context.getClickedPos());
        if (!(be instanceof GraveBlockEntity grave)) {
            return InteractionResult.PASS; // autre bloc : comportement normal
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS; // animation côté client, la décision est côté serveur
        }
        if (player instanceof ServerPlayer sp) {
            tryEngrave(sp, context.getItemInHand(), grave);
        }
        return InteractionResult.SUCCESS;
    }

    /** Clic droit dans le vide : lie la clé vierge à son propriétaire (ou affiche son état). */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        KeyBinding current = stack.get(KeyBinding.TYPE);
        if (current == null || current.isBlank()) {
            stack.set(KeyBinding.TYPE, KeyBinding.forOwner(player.getUUID()));
            player.sendOverlayMessage(Component.translatable("message.soulgrave.key.bound_owner"));
        } else if (current.boundOwner().isPresent() && !current.boundOwner().get().equals(player.getUUID())) {
            player.sendOverlayMessage(Component.translatable("message.soulgrave.key.foreign"));
        } else {
            player.sendOverlayMessage(Component.translatable(current.graveId().isPresent()
                    ? "message.soulgrave.key.info_grave" : "message.soulgrave.key.info_owner"));
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Grave {@code key} pour la tombe {@code grave} si {@code player} en est le propriétaire.
     * Public pour que le lot A puisse l'appeler directement depuis {@code GraveBlock.useItemOn}.
     *
     * @return true si la clé a été gravée
     */
    public static boolean tryEngrave(ServerPlayer player, ItemStack key, GraveBlockEntity grave) {
        if (!(key.getItem() instanceof GraveKeyItem)) {
            return false;
        }
        if (!grave.owner().equals(player.getUUID())) {
            player.sendOverlayMessage(Component.translatable("message.soulgrave.key.not_owner"));
            return false;
        }
        KeyBinding current = key.get(KeyBinding.TYPE);
        if (current != null && current.boundOwner().isPresent() && !current.boundOwner().get().equals(player.getUUID())) {
            player.sendOverlayMessage(Component.translatable("message.soulgrave.key.foreign"));
            return false; // clé d'un autre joueur : on ne la regrave pas
        }
        UUID graveId = grave.graveId();
        GlobalPos where = GlobalPos.of(player.level().dimension(), grave.getBlockPos());
        key.set(KeyBinding.TYPE, KeyBinding.forGrave(player.getUUID(), graveId, where));
        player.sendOverlayMessage(Component.translatable("message.soulgrave.key.engraved"));
        AdvancementHelper.award(player, "engraved_key");
        return true;
    }

    /** Infobulle : état de gravure (signature 1.21.5+, voir API_A_VERIFIER). */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        KeyBinding binding = stack.get(KeyBinding.TYPE);
        if (binding == null || binding.isBlank()) {
            tooltip.accept(Component.translatable("tooltip.soulgrave.key.blank"));
            return;
        }
        Optional<GlobalPos> pos = binding.pos();
        if (binding.graveId().isPresent() && pos.isPresent()) {
            tooltip.accept(Component.translatable("tooltip.soulgrave.key.grave",
                    pos.get().pos().getX(), pos.get().pos().getY(), pos.get().pos().getZ()));
        } else {
            tooltip.accept(Component.translatable("tooltip.soulgrave.key.owner"));
        }
    }
}
