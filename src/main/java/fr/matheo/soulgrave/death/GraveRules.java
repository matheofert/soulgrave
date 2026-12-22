package fr.matheo.soulgrave.death;

/**
 * Règles chiffrées de la tombe (protection, expiration, XP, enchantements) — logique PURE, sans classe Minecraft.
 * Toutes les durées sont en ticks de jeu : elles n'avancent que lorsque le serveur tourne.
 */
public final class GraveRules {
    /** Ticks par minute réelle (20 ticks par seconde). */
    public static final long TICKS_PER_MINUTE = 1200L;
    /** Protection de référence du niveau 1 dans la table : sert de base à la mise à l'échelle par la config. */
    public static final int REFERENCE_PROTECTION_MINUTES = 30;
    /** Valeur de {@code expiresAtTick} signifiant « n'expire jamais ». */
    public static final long NEVER = -1L;

    /** Probabilité de conserver la durabilité selon le niveau de Lien d'âme (1..4). */
    private static final double[] BOND_KEEP_CHANCE = {0.25, 0.5, 0.75, 1.0};
    /** Part de la durabilité maximale perdue quand le tirage échoue. */
    private static final double BOND_DURABILITY_LOSS = 0.25;
    private static final int SIPHON_PERCENT_PER_LEVEL = 10;
    private static final int SIPHON_MAX_PERCENT = 30;

    private GraveRules() {}

    // ------------------------------------------------------------------ Protection et expiration

    /**
     * Durée de protection : valeur de la table de niveaux mise à l'échelle par la config
     * (30 min en config = table telle quelle, 15 = moitié, 0 ou désactivée = aucune protection).
     */
    public static long protectionTicks(int tableMinutes, int configMinutes, boolean enabled, boolean unguarded) {
        if (!enabled || unguarded || configMinutes <= 0 || tableMinutes <= 0) {
            return 0L;
        }
        return tableMinutes * TICKS_PER_MINUTE * configMinutes / REFERENCE_PROTECTION_MINUTES;
    }

    /** Vrai si la tombe est encore protégée à l'instant donné. */
    public static boolean isProtected(long protectedUntilTick, long gameTime, boolean enabled, boolean unguarded) {
        return enabled && !unguarded && gameTime < protectedUntilTick;
    }

    /** Instant d'expiration, ou {@link #NEVER}. */
    public static long expiresAt(long gameTime, int expirationMinutes) {
        return expirationMinutes <= 0 ? NEVER : gameTime + expirationMinutes * TICKS_PER_MINUTE;
    }

    public static boolean isExpired(long expiresAtTick, long gameTime) {
        return expiresAtTick >= 0 && gameTime >= expiresAtTick;
    }

    /** Minutes restantes, arrondies au supérieur (0 si l'instant est passé). */
    public static long minutesLeft(long untilTick, long gameTime) {
        long left = untilTick - gameTime;
        return left <= 0 ? 0 : (left + TICKS_PER_MINUTE - 1) / TICKS_PER_MINUTE;
    }

    // ------------------------------------------------------------------ Expérience

    /**
     * Points d'XP réels d'un joueur. Le compteur {@code totalExperience} de Minecraft n'est pas fiable
     * (il ne baisse pas lors d'un enchantement) : on recalcule depuis le niveau et la barre.
     */
    public static int totalXp(int level, float progress) {
        int safeLevel = Math.max(0, level);
        double bar = Math.max(0f, Math.min(1f, progress)) * (double) xpToNextLevel(safeLevel);
        return (int) Math.min(Integer.MAX_VALUE, Math.round(xpForLevel(safeLevel) + bar));
    }

    /** XP cumulée pour atteindre un niveau en partant de 0 (formules vanilla). */
    static double xpForLevel(int level) {
        double l = level;
        if (level <= 16) {
            return l * l + 6 * l;
        }
        if (level <= 31) {
            return 2.5 * l * l - 40.5 * l + 360;
        }
        return 4.5 * l * l - 162.5 * l + 2220;
    }

    /** XP nécessaire pour passer du niveau donné au suivant (formules vanilla). */
    static long xpToNextLevel(int level) {
        if (level >= 30) {
            return 112L + (level - 30) * 9L;
        }
        return level >= 15 ? 37L + (level - 15) * 5L : 7L + level * 2L;
    }

    /** Bonus du Siphon magique, en points de pourcentage : 10 par niveau cumulé sur l'armure, 30 au maximum. */
    public static int siphonBonusPercent(int totalSiphonLevels) {
        return Math.min(SIPHON_MAX_PERCENT, Math.max(0, totalSiphonLevels) * SIPHON_PERCENT_PER_LEVEL);
    }

    /** XP placée dans la tombe. */
    public static int graveXp(int totalXp, int keptPercent) {
        return percentOf(totalXp, clampPercent(keptPercent));
    }

    /** XP rendue directement au respawn par le Siphon ; tombe + siphon ne dépassent jamais 100 % du total. */
    public static int siphonXp(int totalXp, int keptPercent, int bonusPercent) {
        int kept = clampPercent(keptPercent);
        int combined = clampPercent(kept + Math.max(0, bonusPercent));
        return percentOf(totalXp, combined) - percentOf(totalXp, kept);
    }

    private static int clampPercent(int percent) {
        return Math.max(0, Math.min(100, percent));
    }

    private static int percentOf(int value, int percent) {
        return (int) (Math.max(0, value) * (long) percent / 100L);
    }

    // ------------------------------------------------------------------ Lien d'âme

    /** Vrai si l'objet revient au joueur : la Malédiction de la mort l'emporte toujours sur le Lien d'âme. */
    public static boolean isSoulBound(int soulBondLevel, int curseOfDeathLevel) {
        return soulBondLevel > 0 && curseOfDeathLevel <= 0;
    }

    /** Vrai si l'objet lié garde sa durabilité. {@code roll} est un tirage uniforme dans [0, 1[. */
    public static boolean keepsDurability(int soulBondLevel, double roll) {
        if (soulBondLevel <= 0) {
            return false;
        }
        return roll < BOND_KEEP_CHANCE[Math.min(soulBondLevel, BOND_KEEP_CHANCE.length) - 1];
    }

    /** Usure après un tirage raté : 25 % du maximum en plus, sans jamais casser l'objet (il reste 1 point). */
    public static int damageAfterLoss(int currentDamage, int maxDamage) {
        if (maxDamage <= 1) {
            return currentDamage;
        }
        int loss = (int) Math.ceil(maxDamage * BOND_DURABILITY_LOSS);
        return Math.max(currentDamage, Math.min(maxDamage - 1, currentDamage + loss));
    }
}
