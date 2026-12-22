package fr.matheo.soulgrave.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import java.nio.file.Path;
import java.util.Locale;

/**
 * Configuration du mod ({@code config/soulgrave.json}). Instance immuable, remplacée atomiquement à chaque
 * {@link #load(Path)}. Toutes les valeurs sont bornées ; une config invalide ne lève JAMAIS d'exception
 * (valeurs par défaut + avertissement dans le journal). Aucune dépendance Minecraft : testable en test unitaire pur.
 */
public final class SoulgraveConfig {
    /** Version du format du fichier (pour migrations futures). */
    public static final int FORMAT_VERSION = 1;

    /** Règle de progression du niveau de tombe. */
    public enum LevelRule { SURVIVED_DEATHS, PLAYER_XP, PLAY_TIME }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile SoulgraveConfig instance = new SoulgraveConfig(
            5, 30, true, 0, true, false, LevelRule.SURVIVED_DEATHS, true, 300, true, 600, 5, true, 4);

    private final int maxDeathPoints;
    private final int protectionMinutes;
    private final boolean protectionEnabled;
    private final int expirationMinutes;
    private final boolean respectKeepInventory;
    private final boolean createGraveWithKeepInventory;
    private final LevelRule levelRule;
    private final boolean masterKeyEnabled;
    private final int masterKeyCooldownSeconds;
    private final boolean masterKeyAuditLog;
    private final int recallCooldownSeconds;
    private final int recallXpLevelCost;
    private final boolean recallSafetyCheck;
    private final int searchRadiusBase;

    private SoulgraveConfig(int maxDeathPoints, int protectionMinutes, boolean protectionEnabled, int expirationMinutes,
                            boolean respectKeepInventory, boolean createGraveWithKeepInventory, LevelRule levelRule,
                            boolean masterKeyEnabled, int masterKeyCooldownSeconds, boolean masterKeyAuditLog,
                            int recallCooldownSeconds, int recallXpLevelCost, boolean recallSafetyCheck, int searchRadiusBase) {
        this.maxDeathPoints = maxDeathPoints;
        this.protectionMinutes = protectionMinutes;
        this.protectionEnabled = protectionEnabled;
        this.expirationMinutes = expirationMinutes;
        this.respectKeepInventory = respectKeepInventory;
        this.createGraveWithKeepInventory = createGraveWithKeepInventory;
        this.levelRule = levelRule;
        this.masterKeyEnabled = masterKeyEnabled;
        this.masterKeyCooldownSeconds = masterKeyCooldownSeconds;
        this.masterKeyAuditLog = masterKeyAuditLog;
        this.recallCooldownSeconds = recallCooldownSeconds;
        this.recallXpLevelCost = recallXpLevelCost;
        this.recallSafetyCheck = recallSafetyCheck;
        this.searchRadiusBase = searchRadiusBase;
    }

    /** Instance courante (jamais null ; valeurs par défaut tant que {@link #load} n'a pas été appelé). */
    public static SoulgraveConfig get() { return instance; }

    /** Une configuration 100 % par défaut (utile aux tests). */
    public static SoulgraveConfig defaults() { return parse(null); }

    /**
     * Charge (ou crée) le fichier de config, borne les valeurs, installe l'instance et charge aussi la table de
     * niveaux voisine {@code soulgrave_levels.json} (même dossier). Ne lève jamais d'exception.
     */
    public static SoulgraveConfig load(Path file) {
        SoulgraveConfig cfg;
        try {
            JsonObject json = ConfigLoader.readObject(file);
            cfg = parse(json);
            // Fichier absent => on écrit les défauts. Fichier invalide => on le laisse intact (l'admin corrige).
            if (file != null && !java.nio.file.Files.exists(file)) {
                ConfigLoader.writeAtomic(file, cfg.toJson());
            }
        } catch (Throwable t) { // filet de sécurité ultime : jamais de crash au démarrage
            ConfigLoader.LOGGER.warn("Erreur inattendue de configuration, défauts utilisés.", t);
            cfg = parse(null);
        }
        instance = cfg;
        if (file != null) {
            GraveLevels.load(file.resolveSibling("soulgrave_levels.json"));
        }
        return cfg;
    }

    /** Parse un objet JSON (null = tout par défaut) en appliquant bornes et défauts. Pure et testable. */
    static SoulgraveConfig parse(JsonObject o) {
        LevelRule rule = LevelRule.SURVIVED_DEATHS;
        String ruleStr = ConfigLoader.readString(o, "levelRule", rule.name());
        try {
            rule = LevelRule.valueOf(ruleStr.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            ConfigLoader.LOGGER.warn("levelRule '{}' inconnue (SURVIVED_DEATHS, PLAYER_XP, PLAY_TIME) => SURVIVED_DEATHS", ruleStr);
        }
        return new SoulgraveConfig(
                ConfigLoader.readInt(o, "maxDeathPoints", 5, 1, 50),
                ConfigLoader.readInt(o, "protectionMinutes", 30, 0, 10080),
                ConfigLoader.readBool(o, "protectionEnabled", true),
                ConfigLoader.readInt(o, "expirationMinutes", 0, 0, 525600),
                ConfigLoader.readBool(o, "respectKeepInventory", true),
                ConfigLoader.readBool(o, "createGraveWithKeepInventory", false),
                rule,
                ConfigLoader.readBool(o, "masterKeyEnabled", true),
                ConfigLoader.readInt(o, "masterKeyCooldownSeconds", 300, 0, 86400),
                ConfigLoader.readBool(o, "masterKeyAuditLog", true),
                ConfigLoader.readInt(o, "recallCooldownSeconds", 600, 0, 86400),
                ConfigLoader.readInt(o, "recallXpLevelCost", 5, 0, 100),
                ConfigLoader.readBool(o, "recallSafetyCheck", true),
                ConfigLoader.readInt(o, "searchRadiusBase", 4, 1, 32));
    }

    /** Sérialise la config (format du fichier). */
    String toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("version", FORMAT_VERSION);
        o.addProperty("maxDeathPoints", maxDeathPoints);
        o.addProperty("protectionEnabled", protectionEnabled);
        o.addProperty("protectionMinutes", protectionMinutes);
        o.addProperty("expirationMinutes", expirationMinutes);
        o.addProperty("respectKeepInventory", respectKeepInventory);
        o.addProperty("createGraveWithKeepInventory", createGraveWithKeepInventory);
        o.addProperty("levelRule", levelRule.name());
        o.addProperty("masterKeyEnabled", masterKeyEnabled);
        o.addProperty("masterKeyCooldownSeconds", masterKeyCooldownSeconds);
        o.addProperty("masterKeyAuditLog", masterKeyAuditLog);
        o.addProperty("recallCooldownSeconds", recallCooldownSeconds);
        o.addProperty("recallXpLevelCost", recallXpLevelCost);
        o.addProperty("recallSafetyCheck", recallSafetyCheck);
        o.addProperty("searchRadiusBase", searchRadiusBase);
        return GSON.toJson(o);
    }

    // ---- Getters (lecture seule) ----
    /** Nombre max de points de mort conservés par joueur (1..50). */
    public int maxDeathPoints() { return maxDeathPoints; }
    /** Durée de base de protection en minutes (0..10080 ; 0 = aucune protection). */
    public int protectionMinutes() { return protectionMinutes; }
    public boolean protectionEnabled() { return protectionEnabled; }
    /** Expiration en minutes (0 = jamais). */
    public int expirationMinutes() { return expirationMinutes; }
    public boolean respectKeepInventory() { return respectKeepInventory; }
    public boolean createGraveWithKeepInventory() { return createGraveWithKeepInventory; }
    public LevelRule levelRule() { return levelRule; }
    public boolean masterKeyEnabled() { return masterKeyEnabled; }
    public int masterKeyCooldownSeconds() { return masterKeyCooldownSeconds; }
    public boolean masterKeyAuditLog() { return masterKeyAuditLog; }
    public int recallCooldownSeconds() { return recallCooldownSeconds; }
    public int recallXpLevelCost() { return recallXpLevelCost; }
    public boolean recallSafetyCheck() { return recallSafetyCheck; }
    public int searchRadiusBase() { return searchRadiusBase; }

    /** Ticks de protection de base : minutes * 1200 (ticks serveur actifs). */
    public long protectionTicks() { return (long) protectionMinutes * 1200L; }
    /** Ticks avant expiration, ou -1 si jamais. */
    public long expirationTicks() { return expirationMinutes <= 0 ? -1L : (long) expirationMinutes * 1200L; }
}
