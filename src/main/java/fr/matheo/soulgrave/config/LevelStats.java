package fr.matheo.soulgrave.config;

/**
 * Caractéristiques d'un niveau de tombe (contrat d'architecture : signature exacte).
 *
 * @param level             niveau 1..5
 * @param protectionMinutes durée de protection de ce niveau, en minutes (avant mise à l'échelle par la config)
 * @param safetyRadius      rayon de sécurité pour le placement (blocs)
 * @param xpKeptPercent     pourcentage d'XP conservé dans la tombe (0..100)
 * @param modSlots          capacité supplémentaire pour les objets de mods
 * @param particle          identifiant de particule (chaîne, ex. "soulgrave:grave_ambient") ; interprété côté client
 */
public record LevelStats(int level, int protectionMinutes, int safetyRadius, int xpKeptPercent, int modSlots, String particle) {}
