package fr.matheo.soulgrave.death;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

import fr.matheo.soulgrave.Soulgrave;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** API publique de Soulgrave pour les autres mods. */
public final class GraveApi {
    private static final List<ExtraInventoryProvider> PROVIDERS = new CopyOnWriteArrayList<>();

    private GraveApi() {}

    /** Enregistre un inventaire supplémentaire (à appeler pendant l'initialisation du mod). */
    public static void register(ExtraInventoryProvider provider) {
        PROVIDERS.add(Objects.requireNonNull(provider, "provider"));
    }

    /** Ce qu'un fournisseur a déclaré pour un joueur donné. */
    record Collected(ExtraInventoryProvider provider, List<ItemStack> stacks) {}

    /**
     * Interroge tous les fournisseurs. Un fournisseur en erreur est ignoré ET ne sera pas vidé :
     * ses objets restent dans son inventaire, rien n'est perdu ni dupliqué.
     */
    static List<Collected> collectAll(ServerPlayer player) {
        List<Collected> out = new ArrayList<>();
        for (ExtraInventoryProvider provider : PROVIDERS) {
            try {
                List<ItemStack> copies = new ArrayList<>();
                for (ItemStack stack : provider.collect(player)) {
                    if (stack != null && !stack.isEmpty()) {
                        copies.add(stack.copy());
                    }
                }
                if (!copies.isEmpty()) {
                    out.add(new Collected(provider, copies));
                }
            } catch (RuntimeException e) {
                Soulgrave.LOGGER.error("Inventaire supplémentaire ignoré ({}) : erreur à la collecte.",
                        provider.getClass().getName(), e);
            }
        }
        return out;
    }

    /** Vide les fournisseurs dont les objets viennent d'être mis en sûreté. */
    static void clearAll(ServerPlayer player, List<Collected> collected) {
        for (Collected c : collected) {
            try {
                c.provider().clear(player);
            } catch (RuntimeException e) {
                Soulgrave.LOGGER.error("Inventaire supplémentaire non vidé ({}) : duplication possible pour {}.",
                        c.provider().getClass().getName(), player.getUUID(), e);
            }
        }
    }
}
