package fr.matheo.soulgrave.item;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cooldown + journal de la clé spéciale. La décision ({@link #check}) et le formatage du journal
 * ({@link #formatEntry}) sont PURS (testables sans Minecraft) ; seule {@link #log} touche au logger.
 */
public final class MasterKeyAudit {

    private static final Logger LOGGER = LoggerFactory.getLogger("Soulgrave/MasterKey");

    /** Instance partagée côté serveur. */
    public static final MasterKeyAudit INSTANCE = new MasterKeyAudit();

    /** Raison d'un refus. */
    public enum Reason { OK, DISABLED, COOLDOWN }

    /** Résultat d'une vérification. {@code remainingTicks} n'a de sens que pour COOLDOWN. */
    public record Decision(boolean allowed, Reason reason, long remainingTicks) {}

    private final PlayerCooldowns cooldowns = new PlayerCooldowns();

    /**
     * Décide si le joueur peut utiliser la clé spéciale ; si oui, démarre son cooldown.
     *
     * @param enabled         option de config « clé spéciale activée »
     * @param cooldownSeconds cooldown configuré (0 = aucun)
     */
    public Decision check(UUID player, long nowTicks, boolean enabled, int cooldownSeconds) {
        if (!enabled) {
            return new Decision(false, Reason.DISABLED, 0L);
        }
        long cd = Math.max(0L, cooldownSeconds) * 20L;
        long remaining = cooldowns.remainingTicks(player, nowTicks, cd);
        if (remaining > 0L) {
            return new Decision(false, Reason.COOLDOWN, remaining);
        }
        cooldowns.record(player, nowTicks);
        return new Decision(true, Reason.OK, 0L);
    }

    /** Accès à la table (pour une commande d'admin de remise à zéro, par exemple). */
    public PlayerCooldowns cooldowns() {
        return cooldowns;
    }

    /** Ligne de journal (pure). */
    public static String formatEntry(String playerName, UUID playerId, UUID graveId, UUID graveOwner,
                                     String dimension, int x, int y, int z) {
        return "Clé spéciale utilisée par " + playerName + " (" + playerId + ") sur la tombe " + graveId
                + " appartenant à " + graveOwner + " en " + dimension + " [" + x + ", " + y + ", " + z + "]";
    }

    /** Écrit une ligne dans le journal serveur (niveau INFO). */
    public static void log(String line) {
        LOGGER.info(line);
    }
}
