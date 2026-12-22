package fr.matheo.soulgrave.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

/** Tests PURS de {@link PlayerCooldowns} et {@link MasterKeyAudit} (décision + format de journal). */
class CooldownAndAuditTest {

    private static final UUID A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID B = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    // ---------------------------------------------------------------- PlayerCooldowns

    @Test
    void cooldown_jamaisUtilise_estLibre() {
        assertEquals(0L, new PlayerCooldowns().remainingTicks(A, 100, 600));
    }

    @Test
    void cooldown_decompte_puisSEcoule() {
        PlayerCooldowns c = new PlayerCooldowns();
        c.record(A, 1000);
        assertEquals(600, c.remainingTicks(A, 1000, 600));
        assertEquals(100, c.remainingTicks(A, 1500, 600));
        assertEquals(0, c.remainingTicks(A, 1600, 600));
        assertEquals(0, c.remainingTicks(A, 99_999, 600));
    }

    @Test
    void cooldown_nulOuNegatif_neBloquePas() {
        PlayerCooldowns c = new PlayerCooldowns();
        c.record(A, 1000);
        assertEquals(0, c.remainingTicks(A, 1000, 0));
        assertEquals(0, c.remainingTicks(A, 1000, -5));
    }

    @Test
    void cooldown_horlogeQuiRecule_estConsidereEcoule() {
        PlayerCooldowns c = new PlayerCooldowns();
        c.record(A, 5000);
        assertEquals(0, c.remainingTicks(A, 100, 600));
    }

    @Test
    void cooldown_parJoueur_etTryAcquire() {
        PlayerCooldowns c = new PlayerCooldowns();
        assertTrue(c.tryAcquire(A, 0, 100));
        assertFalse(c.tryAcquire(A, 50, 100), "encore en cooldown");
        assertTrue(c.tryAcquire(B, 50, 100), "un autre joueur n'est pas concerné");
        assertTrue(c.tryAcquire(A, 100, 100), "écoulé exactement");
    }

    @Test
    void cooldown_clear() {
        PlayerCooldowns c = new PlayerCooldowns();
        c.record(A, 0);
        c.record(B, 0);
        c.clear(A);
        assertEquals(0, c.remainingTicks(A, 1, 100));
        assertEquals(99, c.remainingTicks(B, 1, 100));
        c.clearAll();
        assertEquals(0, c.remainingTicks(B, 1, 100));
    }

    // ---------------------------------------------------------------- MasterKeyAudit

    @Test
    void audit_desactivee_refuseSansDemarrerLeCooldown() {
        MasterKeyAudit audit = new MasterKeyAudit();
        MasterKeyAudit.Decision d = audit.check(A, 0, false, 300);
        assertFalse(d.allowed());
        assertEquals(MasterKeyAudit.Reason.DISABLED, d.reason());
        assertTrue(audit.check(A, 1, true, 300).allowed(), "le refus « désactivée » n'a rien consommé");
    }

    @Test
    void audit_cooldown_secondeUtilisationRefusee() {
        MasterKeyAudit audit = new MasterKeyAudit();
        MasterKeyAudit.Decision first = audit.check(A, 1000, true, 300);
        assertTrue(first.allowed());
        assertEquals(MasterKeyAudit.Reason.OK, first.reason());

        MasterKeyAudit.Decision second = audit.check(A, 1000 + 20L * 100, true, 300);
        assertFalse(second.allowed());
        assertEquals(MasterKeyAudit.Reason.COOLDOWN, second.reason());
        assertEquals(20L * 300 - 20L * 100, second.remainingTicks());

        assertTrue(audit.check(A, 1000 + 20L * 300, true, 300).allowed(), "autorisée à la fin exacte du cooldown");
    }

    @Test
    void audit_refusDuCooldown_neLeProlongePas() {
        MasterKeyAudit audit = new MasterKeyAudit();
        assertTrue(audit.check(A, 0, true, 10).allowed());
        assertFalse(audit.check(A, 100, true, 10).allowed());
        assertTrue(audit.check(A, 200, true, 10).allowed(), "200 ticks = fin du cooldown initial");
    }

    @Test
    void audit_cooldownZero_toujoursAutorise() {
        MasterKeyAudit audit = new MasterKeyAudit();
        assertTrue(audit.check(A, 5, true, 0).allowed());
        assertTrue(audit.check(A, 5, true, 0).allowed());
        assertTrue(audit.check(A, 5, true, -3).allowed());
    }

    @Test
    void audit_independantParJoueur_etReinitialisation() {
        MasterKeyAudit audit = new MasterKeyAudit();
        assertTrue(audit.check(A, 0, true, 60).allowed());
        assertTrue(audit.check(B, 0, true, 60).allowed());
        assertFalse(audit.check(A, 1, true, 60).allowed());
        audit.cooldowns().clear(A);
        assertTrue(audit.check(A, 2, true, 60).allowed());
    }

    @Test
    void audit_formatDuJournal() {
        UUID grave = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
        String line = MasterKeyAudit.formatEntry("Admin", A, grave, B, "minecraft:overworld", 10, -4, 25);
        assertTrue(line.contains("Admin"));
        assertTrue(line.contains(A.toString()));
        assertTrue(line.contains(grave.toString()));
        assertTrue(line.contains(B.toString()));
        assertTrue(line.contains("minecraft:overworld"));
        assertTrue(line.contains("[10, -4, 25]"));
    }
}
