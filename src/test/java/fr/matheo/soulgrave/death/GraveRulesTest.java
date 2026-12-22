package fr.matheo.soulgrave.death;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Tests PURS de {@link GraveRules} (XP, protection, expiration, Lien d'âme). */
class GraveRulesTest {

    // ---------------------------------------------------------------- Protection / expiration

    @Test
    void protection_miseAEchelleParLaConfig() {
        assertEquals(30 * 1200L, GraveRules.protectionTicks(30, 30, true, false));
        assertEquals(30 * 1200L / 2, GraveRules.protectionTicks(30, 15, true, false));
        assertEquals(120 * 1200L * 60 / 30, GraveRules.protectionTicks(120, 60, true, false));
    }

    @Test
    void protection_desactiveeOuNulleOuSansGarde() {
        assertEquals(0L, GraveRules.protectionTicks(30, 30, false, false));
        assertEquals(0L, GraveRules.protectionTicks(30, 0, true, false));
        assertEquals(0L, GraveRules.protectionTicks(0, 30, true, false));
        assertEquals(0L, GraveRules.protectionTicks(30, 30, true, true), "enchantement unguarded_grave");
    }

    @Test
    void estProtegee() {
        assertTrue(GraveRules.isProtected(1000, 999, true, false));
        assertFalse(GraveRules.isProtected(1000, 1000, true, false), "fin de protection incluse");
        assertFalse(GraveRules.isProtected(1000, 10, false, false));
        assertFalse(GraveRules.isProtected(1000, 10, true, true));
    }

    @Test
    void expiration() {
        assertEquals(GraveRules.NEVER, GraveRules.expiresAt(500, 0));
        assertEquals(500 + 1200L, GraveRules.expiresAt(500, 1));
        assertFalse(GraveRules.isExpired(GraveRules.NEVER, Long.MAX_VALUE), "jamais");
        assertFalse(GraveRules.isExpired(1700, 1699));
        assertTrue(GraveRules.isExpired(1700, 1700));
    }

    @Test
    void minutesRestantes_arrondiesAuSuperieur() {
        assertEquals(0, GraveRules.minutesLeft(100, 100));
        assertEquals(0, GraveRules.minutesLeft(100, 200));
        assertEquals(1, GraveRules.minutesLeft(1201, 1));
        assertEquals(2, GraveRules.minutesLeft(1202, 1));
        assertEquals(30, GraveRules.minutesLeft(36000, 0));
    }

    // ---------------------------------------------------------------- XP

    @Test
    void totalXp_valeursVanilla() {
        assertEquals(0, GraveRules.totalXp(0, 0f));
        assertEquals(160, GraveRules.totalXp(10, 0f));
        assertEquals(550, GraveRules.totalXp(20, 0f));
        assertEquals(1395, GraveRules.totalXp(30, 0f));
        assertEquals(55, GraveRules.totalXp(5, 0f));
    }

    @Test
    void totalXp_barreEtBornes() {
        // Niveau 0 : 7 points pour passer au niveau 1 ; barre à moitié => 3.5 arrondi à 4.
        assertEquals(4, GraveRules.totalXp(0, 0.5f));
        assertEquals(GraveRules.totalXp(10, 1f), GraveRules.totalXp(10, 5f), "barre bornée à 1");
        assertEquals(0, GraveRules.totalXp(-3, -1f), "valeurs négatives ramenées à 0");
    }

    @Test
    void graveXp_pourcentageBorne() {
        assertEquals(400, GraveRules.graveXp(1000, 40));
        assertEquals(1000, GraveRules.graveXp(1000, 150));
        assertEquals(0, GraveRules.graveXp(1000, -20));
        assertEquals(0, GraveRules.graveXp(-50, 40));
    }

    @Test
    void siphon_bonusEtPlafond() {
        assertEquals(0, GraveRules.siphonBonusPercent(0));
        assertEquals(20, GraveRules.siphonBonusPercent(2));
        assertEquals(30, GraveRules.siphonBonusPercent(3));
        assertEquals(30, GraveRules.siphonBonusPercent(9));
        assertEquals(0, GraveRules.siphonBonusPercent(-4));
    }

    @Test
    void siphonXp_jamaisPlusDe100PourCent() {
        assertEquals(200, GraveRules.siphonXp(1000, 40, 20));
        assertEquals(600, GraveRules.siphonXp(1000, 40, 100));
        int total = 997;
        int grave = GraveRules.graveXp(total, 85);
        int siphon = GraveRules.siphonXp(total, 85, 30);
        assertTrue(grave + siphon <= total, "pas de création d'XP");
        assertEquals(total, grave + siphon, "tombe + siphon = 100 % (arrondis cohérents)");
    }

    // ---------------------------------------------------------------- Lien d'âme

    @Test
    void lienDAme_etMalediction() {
        assertTrue(GraveRules.isSoulBound(1, 0));
        assertFalse(GraveRules.isSoulBound(0, 0));
        assertFalse(GraveRules.isSoulBound(3, 1), "la malédiction l'emporte");
    }

    @Test
    void durabiliteConservee() {
        assertTrue(GraveRules.keepsDurability(1, 0.24));
        assertFalse(GraveRules.keepsDurability(1, 0.25));
        assertTrue(GraveRules.keepsDurability(2, 0.49));
        assertTrue(GraveRules.keepsDurability(4, 0.9999));
        assertTrue(GraveRules.keepsDurability(9, 0.9999), "niveau > 4 traité comme 4");
        assertFalse(GraveRules.keepsDurability(0, 0.0));
    }

    @Test
    void usureApresTirageRate() {
        assertEquals(25, GraveRules.damageAfterLoss(0, 100));
        assertEquals(99, GraveRules.damageAfterLoss(90, 100), "ne casse jamais l'objet");
        assertEquals(99, GraveRules.damageAfterLoss(99, 100));
        assertEquals(10, GraveRules.damageAfterLoss(10, 1), "objet à 1 point : inchangé");
    }
}
