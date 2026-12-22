package fr.matheo.soulgrave.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Tests PURS de la config : bornes, défauts, config invalide, sérialisation Gson. Même paquet : accès à {@code parse}/{@code toJson}. */
class SoulgraveConfigTest {

    @TempDir
    Path dir;

    /** Remet les singletons (config + niveaux) aux valeurs par défaut pour ne pas polluer les autres tests. */
    @AfterEach
    void resetSingletons() {
        SoulgraveConfig.load(null);
        GraveLevels.load(null);
    }

    private static JsonObject json(String s) {
        return JsonParser.parseString(s).getAsJsonObject();
    }

    @Test
    void defauts_conformesAuContrat() {
        SoulgraveConfig c = SoulgraveConfig.defaults();
        assertEquals(5, c.maxDeathPoints());
        assertEquals(30, c.protectionMinutes());
        assertTrue(c.protectionEnabled());
        assertEquals(0, c.expirationMinutes());
        assertTrue(c.respectKeepInventory());
        assertFalse(c.createGraveWithKeepInventory());
        assertEquals(SoulgraveConfig.LevelRule.SURVIVED_DEATHS, c.levelRule());
        assertTrue(c.masterKeyEnabled());
        assertEquals(300, c.masterKeyCooldownSeconds());
        assertTrue(c.masterKeyAuditLog());
        assertEquals(600, c.recallCooldownSeconds());
        assertEquals(5, c.recallXpLevelCost());
        assertTrue(c.recallSafetyCheck());
        assertEquals(4, c.searchRadiusBase());
        assertEquals(30 * 1200L, c.protectionTicks());
        assertEquals(-1L, c.expirationTicks());
    }

    @Test
    void valeursHorsBornes_sontBornees() {
        SoulgraveConfig c = SoulgraveConfig.parse(json("""
                {"maxDeathPoints": 999, "protectionMinutes": -5, "expirationMinutes": 99999999,
                 "masterKeyCooldownSeconds": 1000000, "recallXpLevelCost": -1, "searchRadiusBase": 0}"""));
        assertEquals(50, c.maxDeathPoints());
        assertEquals(0, c.protectionMinutes());
        assertEquals(525600, c.expirationMinutes());
        assertEquals(86400, c.masterKeyCooldownSeconds());
        assertEquals(0, c.recallXpLevelCost());
        assertEquals(1, c.searchRadiusBase());
        assertEquals(1, SoulgraveConfig.parse(json("{\"maxDeathPoints\": 0}")).maxDeathPoints());
    }

    @Test
    void typesInvalides_retombentSurLesDefauts() {
        SoulgraveConfig c = SoulgraveConfig.parse(json("""
                {"maxDeathPoints": "beaucoup", "protectionEnabled": "oui", "protectionMinutes": [1,2],
                 "masterKeyAuditLog": 12, "levelRule": 7, "searchRadiusBase": null}"""));
        assertEquals(5, c.maxDeathPoints());
        assertTrue(c.protectionEnabled());
        assertEquals(30, c.protectionMinutes());
        assertTrue(c.masterKeyAuditLog());
        assertEquals(SoulgraveConfig.LevelRule.SURVIVED_DEATHS, c.levelRule());
        assertEquals(4, c.searchRadiusBase());
    }

    @Test
    void levelRule_insensibleALaCasse_etInconnueRetombeSurDefaut() {
        assertEquals(SoulgraveConfig.LevelRule.PLAYER_XP, SoulgraveConfig.parse(json("{\"levelRule\":\"player_xp\"}")).levelRule());
        assertEquals(SoulgraveConfig.LevelRule.PLAY_TIME, SoulgraveConfig.parse(json("{\"levelRule\":\"PLAY_TIME\"}")).levelRule());
        assertEquals(SoulgraveConfig.LevelRule.SURVIVED_DEATHS, SoulgraveConfig.parse(json("{\"levelRule\":\"nimporte\"}")).levelRule());
    }

    @Test
    void parseNull_donneLesDefauts() {
        assertEquals(SoulgraveConfig.defaults().toJson(), SoulgraveConfig.parse(null).toJson());
    }

    @Test
    void fichierInvalide_pasDException_defautsEtFichierIntact() throws IOException {
        Path file = dir.resolve("soulgrave.json");
        Files.writeString(file, "{ ceci n'est pas du json", StandardCharsets.UTF_8);
        SoulgraveConfig c = assertDoesNotThrow(() -> SoulgraveConfig.load(file));
        assertEquals(SoulgraveConfig.defaults().toJson(), c.toJson());
        assertEquals("{ ceci n'est pas du json", Files.readString(file), "le fichier de l'admin n'est pas écrasé");
        assertEquals(c.toJson(), SoulgraveConfig.get().toJson(), "l'instance courante est celle chargée");
    }

    @Test
    void racineNonObjet_donneLesDefauts() throws IOException {
        Path file = dir.resolve("soulgrave.json");
        Files.writeString(file, "[1,2,3]", StandardCharsets.UTF_8);
        assertEquals(SoulgraveConfig.defaults().toJson(), assertDoesNotThrow(() -> SoulgraveConfig.load(file)).toJson());
    }

    @Test
    void fichierAbsent_estCreeAvecLesDefauts_etLaTableDeNiveauxAussi() {
        Path file = dir.resolve("sous/dossier/soulgrave.json");
        SoulgraveConfig c = SoulgraveConfig.load(file);
        assertTrue(Files.isRegularFile(file));
        assertTrue(Files.isRegularFile(file.resolveSibling("soulgrave_levels.json")));
        assertEquals(c.toJson(), SoulgraveConfig.parse(json(readString(file))).toJson());
    }

    @Test
    void serialisationGson_allerRetour() {
        SoulgraveConfig c = SoulgraveConfig.parse(json("""
                {"maxDeathPoints": 12, "protectionMinutes": 90, "protectionEnabled": false, "expirationMinutes": 60,
                 "levelRule": "PLAYER_XP", "masterKeyEnabled": false, "recallCooldownSeconds": 42}"""));
        JsonObject out = JsonParser.parseString(c.toJson()).getAsJsonObject();
        assertEquals(SoulgraveConfig.FORMAT_VERSION, out.get("version").getAsInt());
        assertEquals(12, out.get("maxDeathPoints").getAsInt());
        assertFalse(out.get("protectionEnabled").getAsBoolean());
        assertEquals("PLAYER_XP", out.get("levelRule").getAsString());
        // aller-retour complet
        assertEquals(c.toJson(), SoulgraveConfig.parse(out).toJson());
    }

    @Test
    void gsonSerialiseLesStatsDeNiveau() {
        Gson gson = new Gson();
        LevelStats s = GraveLevels.defaults().statsOf(3);
        LevelStats back = gson.fromJson(gson.toJson(s), LevelStats.class);
        assertEquals(s, back);
        assertNotNull(back.particle());
    }

    private static String readString(Path p) {
        try {
            return Files.readString(p, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }
}
