package fr.matheo.soulgrave.death;

import fr.matheo.soulgrave.Soulgrave;
import fr.matheo.soulgrave.compat.Ids;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Accorde les advancements « déclenchés par le code » ({@code first_grave}, {@code recovered}, {@code engraved_key}).
 * Leur critère unique {@code trigger} est de type {@code minecraft:impossible} (voir {@code data/soulgrave/advancement}).
 * Sans effet, et sans exception, si un datapack a retiré l'advancement ou s'il est déjà obtenu.
 */
public final class AdvancementHelper {
    /** Nom du critère unique de ces advancements. */
    public static final String CRITERION = "trigger";

    private AdvancementHelper() {}

    /** Accorde {@code soulgrave:<id>} au joueur (critère {@link #CRITERION}). */
    public static void award(ServerPlayer player, String id) {
        try {
            MinecraftServer server = player.level().getServer();
            if (server == null) {
                return;
            }
            AdvancementHolder holder = server.getAdvancements().get(Ids.mod(id));
            if (holder == null) {
                Soulgrave.LOGGER.debug("Advancement soulgrave:{} introuvable (retiré par un datapack ?).", id);
                return;
            }
            player.getAdvancements().award(holder, CRITERION);
        } catch (RuntimeException e) {
            // Un succès manqué ne doit jamais casser une mort ou une récupération.
            Soulgrave.LOGGER.warn("Advancement soulgrave:{} non accordé.", id, e);
        }
    }
}
