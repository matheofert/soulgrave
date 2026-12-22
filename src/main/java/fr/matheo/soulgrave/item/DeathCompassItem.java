package fr.matheo.soulgrave.item;

import java.util.Optional;

import fr.matheo.soulgrave.death.data.DeathPoint;
import fr.matheo.soulgrave.death.data.DeathPointsData;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;

/**
 * Boussole de mort : réutilise le composant vanilla {@code lodestone_tracker} (cible = {@link GlobalPos}) pour que
 * le modèle « boussole » vanilla fonctionne sans code client. Toutes les secondes, le SERVEUR met la cible à jour
 * avec la dernière tombe non récupérée ({@code DeathPointsData.latest}). {@code tracked = false} : pas besoin d'un
 * bloc de magnétite à la cible. Dans une autre dimension, l'aiguille tourne (comportement vanilla).
 * <p>
 * Lot D : fournir {@code assets/soulgrave/items/death_compass.json} basé sur le modèle de l'item vanilla compass
 * (range_dispatch sur la propriété {@code compass} avec {@code target: lodestone}).
 */
public class DeathCompassItem extends Item {

    /** Intervalle de mise à jour (ticks) : 1 s, suffisant et peu coûteux. */
    private static final int UPDATE_INTERVAL = 20;

    public DeathCompassItem(Properties properties) {
        super(properties);
    }

    /** Mise à jour périodique de la cible (signature 1.21.5+ : voir API_A_VERIFIER). */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
        if (!(owner instanceof ServerPlayer player) || level.getGameTime() % UPDATE_INTERVAL != 0) {
            return;
        }
        Optional<GlobalPos> target = latestTarget(player);
        LodestoneTracker wanted = new LodestoneTracker(target, false);
        // On n'écrit que si la valeur change, pour éviter de renvoyer le composant au client pour rien.
        if (!wanted.equals(stack.get(DataComponents.LODESTONE_TRACKER))) {
            stack.set(DataComponents.LODESTONE_TRACKER, wanted);
        }
    }

    /** Clic droit : affiche les coordonnées de la dernière tombe (utile hors de sa dimension). */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp) {
            Optional<GlobalPos> target = latestTarget(sp);
            if (target.isPresent()) {
                var p = target.get().pos();
                sp.sendSystemMessage(Component.translatable("message.soulgrave.compass.target",
                        p.getX(), p.getY(), p.getZ(), target.get().dimension().identifier().toString()));
            } else {
                sp.sendOverlayMessage(Component.translatable("message.soulgrave.compass.none"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Dernière tombe non récupérée du joueur, sous forme de position globale. */
    private static Optional<GlobalPos> latestTarget(ServerPlayer player) {
        Optional<DeathPoint> latest = DeathPointsData.get(player.level().getServer()).latest(player.getUUID());
        return latest.map(dp -> GlobalPos.of(dp.dimension(), dp.pos()));
    }
}
