package fr.matheo.soulgrave.death;

import java.util.Optional;

/**
 * Choix de la position d'une tombe — logique PURE, sans aucune classe Minecraft (testable en test unitaire).
 * <p>
 * Une position est valide si : la case est libre (air, plante remplaçable, eau), la case du dessous porte un bloc
 * plein, et la case du dessus est libre elle aussi (tombe accessible). La lave et le vide ne sont jamais valides :
 * la lave n'est ni libre ni porteuse, et sans bloc porteur il n'y a pas de position.
 * <p>
 * On retient la position valide la plus proche (distance euclidienne), en partant de la colonne de la mort puis par
 * anneaux de rayon croissant. À distance égale, on préfère descendre plutôt que monter.
 */
public final class PlacementRules {

    /** Nature d'une case du monde, vue par l'algorithme. */
    public enum Cell {
        /** Air ou bloc remplaçable (herbe, neige fine, feu...). */
        OPEN,
        /** Eau : la tombe peut la remplacer. */
        WATER,
        /** Lave : jamais acceptable. */
        LAVA,
        /** Bloc dont la face supérieure porte une tombe. */
        SUPPORT,
        /** Tout le reste (feuillage, cactus, bloc partiel, portail, zone non chargée...). */
        OBSTACLE;

        /** Vrai si une tombe peut prendre cette place. */
        public boolean isFree() {
            return this == OPEN || this == WATER;
        }
    }

    /** Vue minimale du monde. */
    @FunctionalInterface
    public interface Probe {
        /** Nature de la case ; {@code y} est toujours compris entre {@code minY} et {@code maxY + 1}. */
        Cell at(int x, int y, int z);

        /** Faux pour exclure toute une colonne (non chargée, protection du spawn, hors bordure...). */
        default boolean columnAllowed(int x, int z) {
            return true;
        }
    }

    /** Position entière, indépendante de {@code BlockPos}. */
    public record Spot(int x, int y, int z) {}

    private PlacementRules() {}

    /** Ramène une hauteur dans l'intervalle où une tombe peut exister (il faut un bloc porteur dessous). */
    public static int clampY(int y, int minY, int maxY) {
        return Math.max(minY + 1, Math.min(maxY, y));
    }

    /**
     * Vrai si une tombe peut être posée ici.
     *
     * @param minY hauteur du premier bloc du monde (incluse)
     * @param maxY hauteur maximale autorisée pour la tombe (incluse)
     */
    public static boolean isValid(int x, int y, int z, int minY, int maxY, Probe probe) {
        if (y <= minY || y > maxY) {
            return false;
        }
        // Le bloc porteur est testé en premier : c'est le critère le plus sélectif dans le vide ou dans les airs.
        return probe.at(x, y - 1, z) == Cell.SUPPORT
                && probe.at(x, y, z).isFree()
                && probe.at(x, y + 1, z).isFree();
    }

    /**
     * Position valide la plus proche de {@code start} dans un carré de demi-côté {@code radius}.
     * La hauteur de départ est ramenée dans le monde : une mort dans le vide cherche donc vers le haut.
     */
    public static Optional<Spot> findNearest(Spot start, int radius, int minY, int maxY, Probe probe) {
        if (maxY <= minY) {
            return Optional.empty();
        }
        int startY = clampY(start.y(), minY, maxY);
        Best best = new Best();
        for (int ring = 0; ring <= Math.max(0, radius); ring++) {
            // Aucune colonne de cet anneau ne peut être plus proche que ring : inutile de continuer.
            if ((long) ring * ring >= best.cost) {
                break;
            }
            scanRing(start, startY, ring, 1, minY, maxY, probe, best);
        }
        return Optional.ofNullable(best.spot);
    }

    /**
     * Recherche large et clairsemée (une colonne tous les {@code step} blocs), pour les morts au-dessus du vide
     * quand rien n'existe dans le rayon normal. Renvoie le meilleur résultat du premier anneau qui en contient un.
     */
    public static Optional<Spot> findSparse(Spot start, int fromRadius, int toRadius, int step,
                                            int minY, int maxY, Probe probe) {
        if (maxY <= minY) {
            return Optional.empty();
        }
        int safeStep = Math.max(1, step);
        int startY = clampY(start.y(), minY, maxY);
        for (int ring = Math.max(1, fromRadius); ring <= toRadius; ring += safeStep) {
            Best best = new Best();
            scanRing(start, startY, ring, safeStep, minY, maxY, probe, best);
            if (best.spot != null) {
                return Optional.of(best.spot);
            }
        }
        return Optional.empty();
    }

    /** Parcourt le contour d'un carré de demi-côté {@code ring}, une colonne tous les {@code step} blocs. */
    private static void scanRing(Spot start, int startY, int ring, int step, int minY, int maxY, Probe probe, Best best) {
        if (ring == 0) {
            scanColumn(start.x(), start.z(), 0L, startY, minY, maxY, probe, best);
            return;
        }
        // Les quatre côtés, décalés pour ne pas visiter deux fois les coins.
        for (int i = -ring; i < ring; i += step) {
            long cost = (long) ring * ring + (long) i * i;
            scanColumn(start.x() + i, start.z() - ring, cost, startY, minY, maxY, probe, best);
            scanColumn(start.x() + ring, start.z() + i, cost, startY, minY, maxY, probe, best);
            scanColumn(start.x() - i, start.z() + ring, cost, startY, minY, maxY, probe, best);
            scanColumn(start.x() - ring, start.z() - i, cost, startY, minY, maxY, probe, best);
        }
    }

    /** Cherche dans une colonne, en s'éloignant de la hauteur de départ, tant qu'on peut encore faire mieux. */
    private static void scanColumn(int x, int z, long horizontalCost, int startY, int minY, int maxY,
                                   Probe probe, Best best) {
        if (horizontalCost >= best.cost || !probe.columnAllowed(x, z)) {
            return;
        }
        int reach = Math.max(startY - minY, maxY - startY);
        for (int dy = 0; dy <= reach; dy++) {
            long cost = horizontalCost + (long) dy * dy;
            if (cost >= best.cost) {
                return;
            }
            if (isValid(x, startY - dy, z, minY, maxY, probe)) {
                best.set(new Spot(x, startY - dy, z), cost);
                return;
            }
            if (dy > 0 && isValid(x, startY + dy, z, minY, maxY, probe)) {
                best.set(new Spot(x, startY + dy, z), cost);
                return;
            }
        }
    }

    /** Meilleur candidat courant. */
    private static final class Best {
        private Spot spot;
        private long cost = Long.MAX_VALUE;

        private void set(Spot newSpot, long newCost) {
            this.spot = newSpot;
            this.cost = newCost;
        }
    }
}
