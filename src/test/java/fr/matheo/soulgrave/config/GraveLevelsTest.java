package fr.matheo.soulgrave.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import fr.matheo.soulgrave.config.SoulgraveConfig.LevelRule;

/** Tests PURS de la progression des niveaux de tombe (trois règles), du bornage et des tables invalides. */
class GraveLevelsTest {

    @TempDir
    Path dir;

    @AfterEach
    void reset() {
        SoulgraveConfig.load(null);
        GraveLevels.load(null);
    }

    private final GraveLevels defaults = GraveLevels.defaults();

    private static JsonObject json(String s) {
        return JsonParser.parseString(s).getAsJsonObject();
    }

    // ---------------------------------------------------------------- Règle SURVIVED_DEATHS

    @Test
    void mortsSurvecues_seuils() {
        LevelRule r = LevelRule.SURVIVED_DEATHS;
        assertEquals(1, defaults.levelFor(r, 0, 0, 0));
        assertEquals(1, defaults.levelFor(r, 2, 0, 0));
        assertEquals(2, defaults.levelFor(r, 3, 0, 0));
        assertEquals(3, defaults.levelFor(r, 8, 0, 0));
        assertEquals(4, defaults.levelFor(r, 15, 0, 0));
        assertEquals(5, defaults.levelFor(r, 30, 0, 0));
        assertEquals(5, defaults.levelFor(r, 1_000_000, 0, 0), "plafonné au niveau 5");
        assertEquals(1, defaults.levelFor(r, -4, 0, 0), "valeur négative => niveau 1");
    }

    @Test
    void mortsSurvecues_ignoreLesAutresCompteurs() {
        assertEquals(1, defaults.levelFor(LevelRule.SURVIVED_DEATHS, 0, 100, 999_999_999L));
    }

    // ---------------------------------------------------------------- Règle PLAYER_XP

    @Test
    void niveauxDExperience_seuils() {
        LevelRule r = LevelRule.PLAYER_XP;
        assertEquals(1, defaults.levelFor(r, 99, 9, 0));
        assertEquals(2, defaults.levelFor(r, 0, 10, 0));
        assertEquals(3, defaults.levelFor(r, 0, 20, 0));
        assertEquals(4, defaults.levelFor(r, 0, 30, 0));
        assertEquals(5, defaults.levelFor(r, 0, 40, 0));
        assertEquals(5, defaults.levelFor(r, 0, 5000, 0));
    }

    // ---------------------------------------------------------------- Règle PLAY_TIME

    @Test
    void tempsDeJeu_seuilsEnMinutes() {
        LevelRule r = LevelRule.PLAY_TIME;
        assertEquals(1, defaults.levelFor(r, 0, 0, 119L * 1200L + 1199L));
        assertEquals(2, defaults.levelFor(r, 0, 0, 120L * 1200L));
        assertEquals(3, defaults.levelFor(r, 0, 0, 600L * 1200L));
        assertEquals(4, defaults.levelFor(r, 0, 0, 1800L * 1200L));
        assertEquals(5, defaults.levelFor(r, 0, 0, 3600L * 1200L));
        assertEquals(1, defaults.levelFor(r, 0, 0, -50L), "temps négatif => niveau 1");
        assertEquals(5, defaults.levelFor(r, 0, 0, Long.MAX_VALUE));
    }

    // ---------------------------------------------------------------- Règle globale (config)

    @Test
    void levelForStatique_suitLaRegleDeLaConfig() throws IOException {
        Path cfg = dir.resolve("soulgrave.json");
        Files.writeString(cfg, "{\"levelRule\":\"PLAYER_XP\"}", StandardCharsets.UTF_8);
        SoulgraveConfig.load(cfg);
        assertEquals(3, GraveLevels.levelFor(0, 20, 0L));
        Files.writeString(cfg, "{\"levelRule\":\"SURVIVED_DEATHS\"}", StandardCharsets.UTF_8);
        SoulgraveConfig.load(cfg);
        assertEquals(1, GraveLevels.levelFor(0, 20, 0L));
        assertEquals(2, GraveLevels.levelFor(3, 0, 0L));
    }

    // ---------------------------------------------------------------- Stats et bornage

    @Test
    void stats_valeursParDefaut() {
        assertEquals(new LevelStats(1, 30, 4, 40, 0, "soulgrave:grave_ambient"), GraveLevels.stats(1));
        assertEquals(new LevelStats(5, 120, 12, 100, 9, "soulgrave:grave_ambient"), GraveLevels.stats(5));
    }

    @Test
    void stats_niveauBorne() {
        assertEquals(1, GraveLevels.stats(0).level());
        assertEquals(1, GraveLevels.stats(-99).level());
        assertEquals(5, GraveLevels.stats(6).level());
        assertEquals(5, GraveLevels.stats(Integer.MAX_VALUE).level());
        for (int l = 1; l <= 5; l++) {
            assertEquals(l, GraveLevels.stats(l).level());
        }
    }

    @Test
    void xpKeptPercent_bonusBorneA100() {
        assertEquals(40, GraveLevels.xpKeptPercent(1, 0));
        assertEquals(70, GraveLevels.xpKeptPercent(1, 30));
        assertEquals(100, GraveLevels.xpKeptPercent(4, 30));
        assertEquals(40, GraveLevels.xpKeptPercent(1, -50), "bonus négatif ignoré");
    }

    // ---------------------------------------------------------------- Tables invalides / personnalisées

    @Test
    void tableNulle_donneLesDefauts() {
        assertEquals(defaults.toJson(), GraveLevels.parse(null).toJson());
    }

    @Test
    void tableInvalide_defautsSansException() {
        assertEquals(defaults.toJson(), assertDoesNotThrow(() -> GraveLevels.parse(json("{\"levels\":\"oups\"}"))).toJson());
        assertEquals(defaults.toJson(), assertDoesNotThrow(() -> GraveLevels.parse(json("{\"levels\":[1,\"a\",null,[]]}"))).toJson());
        assertEquals(defaults.toJson(), GraveLevels.parse(json("{}")).toJson());
    }

    @Test
    void entreeInvalide_neRemplaceQueLeChampFautif() {
        GraveLevels t = GraveLevels.parse(json("""
                {"levels":[{"level":2,"protectionMinutes":"abc","safetyRadius":999,"xpKeptPercent":-5,"modSlots":3,"particle":"  "}]}"""));
        LevelStats s = t.statsOf(2);
        assertEquals(45, s.protectionMinutes(), "type invalide => défaut");
        assertEquals(32, s.safetyRadius(), "borné à 32");
        assertEquals(0, s.xpKeptPercent(), "borné à 0");
        assertEquals(3, s.modSlots(), "valeur valide conservée");
        assertEquals("soulgrave:grave_ambient", s.particle(), "chaîne vide => défaut");
        assertEquals(defaults.statsOf(3), t.statsOf(3), "autres niveaux intacts");
    }

    @Test
    void seuilsIncoherents_sontForcesCroissants() {
        GraveLevels t = GraveLevels.parse(json("""
                {"levels":[{"level":2,"requiredDeaths":10},{"level":3,"requiredDeaths":1},
                           {"level":4,"requiredDeaths":2},{"level":5,"requiredDeaths":3},{"level":1,"requiredDeaths":50}]}"""));
        LevelRule r = LevelRule.SURVIVED_DEATHS;
        assertEquals(1, t.levelFor(r, 0, 0, 0), "le niveau 1 est toujours atteignable (seuil forcé à 0)");
        assertEquals(1, t.levelFor(r, 9, 0, 0));
        assertEquals(5, t.levelFor(r, 10, 0, 0), "3, 4 et 5 relevés à 10 : tous atteints en même temps");
    }

    @Test
    void chargementDeFichier_absentInvalideEtValide() throws IOException {
        Path file = dir.resolve("soulgrave_levels.json");
        GraveLevels created = GraveLevels.load(file);
        assertTrue(Files.isRegularFile(file), "créé avec les défauts");
        assertEquals(defaults.toJson(), created.toJson());

        Files.writeString(file, "pas du json {{", StandardCharsets.UTF_8);
        assertEquals(defaults.toJson(), assertDoesNotThrow(() -> GraveLevels.load(file)).toJson());

        Files.writeString(file, "{\"levels\":[{\"level\":1,\"protectionMinutes\":77}]}", StandardCharsets.UTF_8);
        GraveLevels.load(file);
        assertEquals(77, GraveLevels.stats(1).protectionMinutes(), "la table active est remplacée");
    }

    @Test
    void protectionEffective_seloneLaConfig() throws IOException {
        Path cfg = dir.resolve("soulgrave.json");
        Files.writeString(cfg, "{\"protectionMinutes\":60}", StandardCharsets.UTF_8);
        SoulgraveConfig.load(cfg);
        assertEquals(60, GraveLevels.effectiveProtectionMinutes(1), "30 min * (60/30)");
        assertEquals(60L * 1200L, GraveLevels.effectiveProtectionTicks(1));
        Files.writeString(cfg, "{\"protectionEnabled\":false}", StandardCharsets.UTF_8);
        SoulgraveConfig.load(cfg);
        assertEquals(0, GraveLevels.effectiveProtectionMinutes(5));
        Files.writeString(cfg, "{\"protectionMinutes\":0}", StandardCharsets.UTF_8);
        SoulgraveConfig.load(cfg);
        assertEquals(0, GraveLevels.effectiveProtectionMinutes(5));
    }
}
