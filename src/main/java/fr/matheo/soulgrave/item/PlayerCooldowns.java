package fr.matheo.soulgrave.item;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Table de cooldowns par joueur — logique PURE (aucune dépendance Minecraft), donc testable en JUnit.
 * <p>
 * Le temps est exprimé en ticks serveur (temps de jeu). La table vit en mémoire seulement : un
 * redémarrage du serveur remet les cooldowns à zéro (acceptable pour des cooldowns de quelques minutes).
 * Tolère un temps qui « recule » (monde restauré) : dans ce cas le cooldown est considéré écoulé.
 */
public final class PlayerCooldowns {

    /** Dernier instant d'utilisation (en ticks) par joueur. */
    private final Map<UUID, Long> lastUse = new HashMap<>();

    /** Ticks restants avant la prochaine utilisation autorisée (0 = utilisable). */
    public synchronized long remainingTicks(UUID player, long now, long cooldownTicks) {
        if (cooldownTicks <= 0) {
            return 0L;
        }
        Long last = lastUse.get(player);
        if (last == null || now < last) {
            return 0L; // jamais utilisé, ou horloge revenue en arrière
        }
        return Math.max(0L, last + cooldownTicks - now);
    }

    /** Enregistre une utilisation à l'instant {@code now}. */
    public synchronized void record(UUID player, long now) {
        lastUse.put(player, now);
    }

    /** Vérifie puis enregistre en une seule opération ; true si l'utilisation est acceptée. */
    public synchronized boolean tryAcquire(UUID player, long now, long cooldownTicks) {
        if (remainingTicks(player, now, cooldownTicks) > 0L) {
            return false;
        }
        record(player, now);
        return true;
    }

    /** Oublie un joueur (déconnexion, commande d'admin). */
    public synchronized void clear(UUID player) {
        lastUse.remove(player);
    }

    /** Oublie tout le monde. */
    public synchronized void clearAll() {
        lastUse.clear();
    }
}
