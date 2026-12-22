package fr.matheo.soulgrave.death;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.function.BiPredicate;

import org.junit.jupiter.api.Test;

import fr.matheo.soulgrave.death.PlacementRules.Cell;
import fr.matheo.soulgrave.death.PlacementRules.Probe;
import fr.matheo.soulgrave.death.PlacementRules.Spot;

/** Tests PURS de {@link PlacementRules} : aucune classe Minecraft n'est chargée. */
class PlacementRulesTest {

    private static final int MIN_Y = 0;
    private static final int MAX_Y = 128;

    /** Monde plat : bloc porteur à {@code floorY}, air au-dessus, vide dessous (tout est OPEN sauf le sol). */
    private static Probe flat(int floorY, BiPredicate<Integer, Integer> hasFloor) {
        return (x, y, z) -> y == floorY && hasFloor.test(x, z) ? Cell.SUPPORT : Cell.OPEN;
    }

    @Test
    void solGlobalPlat_laTombeEstPoseSurPlace() {
        Optional<Spot> spot = PlacementRules.findNearest(new Spot(0, 64, 0), 4, MIN_Y, MAX_Y, flat(63, (x, z) -> true));
        assertEquals(Optional.of(new Spot(0, 64, 0)), spot);
    }

    @Test
    void mortEnLAir_laTombeDescendJusquAuSol() {
        Optional<Spot> spot = PlacementRules.findNearest(new Spot(0, 70, 0), 4, MIN_Y, MAX_Y, flat(63, (x, z) -> true));
        assertEquals(Optional.of(new Spot(0, 64, 0)), spot);
    }

    @Test
    void vide_aucunBlocPorteur_pasDePosition() {
        Probe empty = (x, y, z) -> Cell.OPEN;
        assertTrue(PlacementRules.findNearest(new Spot(0, 64, 0), 8, MIN_Y, MAX_Y, empty).isEmpty());
    }

    @Test
    void mortSousLeMonde_laRechercheMonteVersLeSol() {
        // Mort en y = -50 alors que le monde commence en 0 : on remonte vers l'îlot situé en y = 40.
        Optional<Spot> spot = PlacementRules.findNearest(new Spot(0, -50, 0), 3, MIN_Y, MAX_Y, flat(40, (x, z) -> Math.abs(x) <= 2 && Math.abs(z) <= 2));
        assertEquals(Optional.of(new Spot(0, 41, 0)), spot);
    }

    @Test
    void lave_neSertJamaisDeSolNiDEmplacement() {
        // Lave partout à y = 63 sauf un îlot de pierre à x = 3.
        Probe p = (x, y, z) -> {
            if (y == 63) return x == 3 && z == 0 ? Cell.SUPPORT : Cell.LAVA;
            return Cell.OPEN;
        };
        assertEquals(Optional.of(new Spot(3, 64, 0)), PlacementRules.findNearest(new Spot(0, 64, 0), 4, MIN_Y, MAX_Y, p));
        // Rayon trop court pour atteindre l'îlot : rien (surtout pas la lave).
        assertTrue(PlacementRules.findNearest(new Spot(0, 64, 0), 2, MIN_Y, MAX_Y, p).isEmpty());
    }

    @Test
    void lave_dansLaCaseDeLaTombe_estRefusee() {
        Probe p = (x, y, z) -> y == 63 ? Cell.SUPPORT : (y == 64 ? Cell.LAVA : Cell.OPEN);
        assertFalse(PlacementRules.isValid(0, 64, 0, MIN_Y, MAX_Y, p));
        assertTrue(PlacementRules.findNearest(new Spot(0, 64, 0), 3, MIN_Y, MAX_Y, p).isEmpty());
    }

    @Test
    void eau_peutEtreRemplaceeMaisNePorteRien() {
        Probe waterAbove = (x, y, z) -> y == 63 ? Cell.SUPPORT : (y == 64 ? Cell.WATER : Cell.OPEN);
        assertTrue(PlacementRules.isValid(0, 64, 0, MIN_Y, MAX_Y, waterAbove));
        Probe waterAsFloor = (x, y, z) -> y == 63 ? Cell.WATER : Cell.OPEN;
        assertFalse(PlacementRules.isValid(0, 64, 0, MIN_Y, MAX_Y, waterAsFloor));
    }

    @Test
    void obstacleAuDessus_refuseLaPosition() {
        Probe p = (x, y, z) -> y == 63 ? Cell.SUPPORT : (y == 65 ? Cell.OBSTACLE : Cell.OPEN);
        assertFalse(PlacementRules.isValid(0, 64, 0, MIN_Y, MAX_Y, p));
    }

    @Test
    void end_ilotCentralLoinDuVide_trouveParRechercheClairsemee() {
        // Dimension « End » simplifiée : un îlot à y = 60, entre x = 40 et 50 ; mort dans le vide en y = -10.
        Probe end = (x, y, z) -> (y == 60 && x >= 40 && x <= 50 && Math.abs(z) <= 5) ? Cell.SUPPORT : Cell.OPEN;
        Spot start = new Spot(0, -10, 0);
        assertTrue(PlacementRules.findNearest(start, 12, MIN_Y, MAX_Y, end).isEmpty(), "rien dans le rayon normal");
        Optional<Spot> fallback = PlacementRules.findSparse(start, 13, 60, 5, MIN_Y, MAX_Y, end);
        assertTrue(fallback.isPresent(), "la recherche de secours doit trouver l'îlot");
        assertEquals(61, fallback.get().y());
        assertTrue(fallback.get().x() >= 40 && fallback.get().x() <= 50);
    }

    @Test
    void rayonCroissant_laPositionLoinPresenteEstTrouveeSeulementAvecUnRayonSuffisant() {
        Probe p = flat(63, (x, z) -> x == 5 && z == 0);
        Spot start = new Spot(0, 64, 0);
        assertTrue(PlacementRules.findNearest(start, 4, MIN_Y, MAX_Y, p).isEmpty());
        assertEquals(Optional.of(new Spot(5, 64, 0)), PlacementRules.findNearest(start, 5, MIN_Y, MAX_Y, p));
        assertEquals(Optional.of(new Spot(5, 64, 0)), PlacementRules.findNearest(start, 20, MIN_Y, MAX_Y, p));
    }

    @Test
    void laPlusProcheGagne() {
        Probe p = flat(63, (x, z) -> z == 0 && (x == 2 || x == 4));
        assertEquals(Optional.of(new Spot(2, 64, 0)), PlacementRules.findNearest(new Spot(0, 64, 0), 8, MIN_Y, MAX_Y, p));
    }

    @Test
    void egaliteVerticale_onPrefereDescendre() {
        // Sols à y = 60 et y = 66 : emplacements 61 et 67, à égale distance de y = 64.
        Probe p = (x, y, z) -> (y == 60 || y == 66) ? Cell.SUPPORT : Cell.OPEN;
        assertEquals(Optional.of(new Spot(0, 61, 0)), PlacementRules.findNearest(new Spot(0, 64, 0), 0, MIN_Y, MAX_Y, p));
    }

    @Test
    void colonneInterdite_estIgnoree() {
        Probe p = new Probe() {
            @Override public Cell at(int x, int y, int z) { return y == 63 ? Cell.SUPPORT : Cell.OPEN; }
            @Override public boolean columnAllowed(int x, int z) { return !(x == 0 && z == 0); }
        };
        Optional<Spot> spot = PlacementRules.findNearest(new Spot(0, 64, 0), 3, MIN_Y, MAX_Y, p);
        assertTrue(spot.isPresent());
        assertFalse(spot.get().x() == 0 && spot.get().z() == 0);
    }

    @Test
    void bornesDuMonde() {
        assertEquals(1, PlacementRules.clampY(-30, 0, 100));
        assertEquals(100, PlacementRules.clampY(500, 0, 100));
        assertEquals(50, PlacementRules.clampY(50, 0, 100));
        Probe p = flat(0, (x, z) -> true);
        assertFalse(PlacementRules.isValid(0, 0, 0, 0, 100, p), "y <= minY refusé");
        assertFalse(PlacementRules.isValid(0, 101, 0, 0, 100, p), "y > maxY refusé");
        assertTrue(PlacementRules.findNearest(new Spot(0, 5, 0), 3, 10, 10, p).isEmpty(), "monde de hauteur nulle");
    }

    @Test
    void rayonNegatifOuNul_netestQueLaColonneDeLaMort() {
        Probe p = flat(63, (x, z) -> x == 1);
        assertTrue(PlacementRules.findNearest(new Spot(0, 64, 0), -5, MIN_Y, MAX_Y, p).isEmpty());
        assertTrue(PlacementRules.findNearest(new Spot(0, 64, 0), 0, MIN_Y, MAX_Y, p).isEmpty());
    }
}
