package fr.matheo.soulgrave.item;

import java.util.Optional;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;

/**
 * Recherche d'un point d'arrivée sûr autour d'une tombe — logique de PARCOURS pure : le test
 * « cette position est-elle sûre ? » est fourni par l'appelant (prédicat), ce qui permet de la tester sans monde.
 * Ordre : anneaux de rayon croissant (distance de Chebyshev), et à chaque colonne on teste d'abord la hauteur
 * d'origine puis +1, -1, +2, -2... Résultat déterministe.
 */
public final class RecallSafety {

    private RecallSafety() {}

    /**
     * @param origin    centre de la recherche (position de la tombe)
     * @param radius    rayon horizontal maximal (>= 0)
     * @param vertical  écart vertical maximal (>= 0)
     * @param minY      hauteur minimale autorisée pour les pieds (incluse)
     * @param maxY      hauteur maximale autorisée pour les pieds (incluse)
     * @param safeFeet  vrai si un joueur peut se tenir debout avec les pieds à cette position
     * @return la première position sûre trouvée, ou vide
     */
    public static Optional<BlockPos> findSafe(BlockPos origin, int radius, int vertical, int minY, int maxY,
                                              Predicate<BlockPos> safeFeet) {
        int r = Math.max(0, radius);
        int v = Math.max(0, vertical);
        for (int d = 0; d <= r; d++) {
            for (int dx = -d; dx <= d; dx++) {
                for (int dz = -d; dz <= d; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != d) {
                        continue; // on ne parcourt que l'anneau courant
                    }
                    for (int k = 0; k <= 2 * v; k++) {
                        // séquence 0, +1, -1, +2, -2 ...
                        int dy = (k % 2 == 1) ? (k + 1) / 2 : -(k / 2);
                        int y = origin.getY() + dy;
                        if (y < minY || y > maxY) {
                            continue;
                        }
                        BlockPos candidate = new BlockPos(origin.getX() + dx, y, origin.getZ() + dz);
                        if (safeFeet.test(candidate)) {
                            return Optional.of(candidate);
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }
}
