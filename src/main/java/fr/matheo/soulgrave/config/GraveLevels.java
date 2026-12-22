package fr.matheo.soulgrave.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Table de progression des niveaux de tombe (1..5) — logique PURE (aucune classe Minecraft).
 * Chargée depuis {@code config/soulgrave_levels.json} ; chaque entrée invalide retombe sur la valeur par défaut.
 * La table active est remplacée atomiquement (volatile) lors d'un rechargement.
 */
public final class GraveLevels {
    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 5;
    public static final int FORMAT_VERSION = 1;
    private static final String DEFAULT_PARTICLE = "soulgrave:grave_ambient";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final LevelStats[] stats = new LevelStats[MAX_LEVEL];
    /** Seuils d'accès par niveau (index 0 = niveau 1, toujours 0). */
    private final int[] requiredDeaths = new int[MAX_LEVEL];
    private final int[] requiredXpLevel = new int[MAX_LEVEL];
    private final int[] requiredPlayMinutes = new int[MAX_LEVEL];

    private GraveLevels() {}

    // ------------------------------------------------------------------ API du contrat

    /** Statistiques du niveau demandé (borné à 1..5). */
    public static LevelStats stats(int level) {
        return current.statsOf(level);
    }

    /** Niveau selon la règle configurée ({@link SoulgraveConfig#levelRule()}). */
    public static int levelFor(int survivedDeaths, int playerXpLevel, long playTimeTicks) {
        return current.levelFor(SoulgraveConfig.get().levelRule(), survivedDeaths, playerXpLevel, playTimeTicks);
    }

    /**
     * Recharge la table depuis {@code config/soulgrave_levels.json} (dossier de config Fabric) et l'installe.
     * Nécessite Fabric Loader ; pour un test pur utiliser {@link #load(Path)}.
     */
    public static GraveLevels loadDefaults() {
        Path file = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("soulgrave_levels.json");
        return load(file);
    }

    // ------------------------------------------------------------------ Extensions (non contractuelles)

    /** Table par défaut (sans fichier), non installée. */
    public static GraveLevels defaults() {
        return parse(null);
    }

    /** Table active actuelle. */
    public static GraveLevels active() { return current; }

    /**
     * Charge la table depuis un fichier (le crée avec les défauts s'il n'existe pas), l'installe et la renvoie.
     * Ne lève jamais d'exception.
     */
    public static GraveLevels load(Path file) {
        GraveLevels table;
        try {
            JsonObject json = ConfigLoader.readObject(file);
            table = parse(json);
            if (file != null && !Files.exists(file)) {
                ConfigLoader.writeAtomic(file, table.toJson());
            }
        } catch (Throwable t) {
            ConfigLoader.LOGGER.warn("Table de niveaux invalide, défauts utilisés.", t);
            table = defaults();
        }
        current = table;
        return table;
    }

    /**
     * Protection effective en minutes pour un niveau : 0 si désactivée en config ; sinon valeur de la table mise à
     * l'échelle par {@code protectionMinutes / 30} (30 = valeur de référence du niveau 1), bornée à 10080.
     */
    public static int effectiveProtectionMinutes(int level) {
        SoulgraveConfig c = SoulgraveConfig.get();
        if (!c.protectionEnabled() || c.protectionMinutes() <= 0) return 0;
        long scaled = Math.round(stats(level).protectionMinutes() * (c.protectionMinutes() / 30.0));
        return (int) Math.max(0, Math.min(10080, scaled));
    }

    /** Ticks de protection effectifs pour un niveau (minutes * 1200). */
    public static long effectiveProtectionTicks(int level) {
        return effectiveProtectionMinutes(level) * 1200L;
    }

    /** Pourcentage d'XP conservé au niveau donné + bonus éventuel (siphon), borné à 100. */
    public static int xpKeptPercent(int level, int bonusPercent) {
        return Math.max(0, Math.min(100, stats(level).xpKeptPercent() + Math.max(0, bonusPercent)));
    }

    /** Calcul pur du niveau (testable sans config globale) : plus haut niveau dont le seuil est atteint. */
    public int levelFor(SoulgraveConfig.LevelRule rule, int survivedDeaths, int playerXpLevel, long playTimeTicks) {
        long playMinutes = Math.max(0L, playTimeTicks) / 1200L;
        int result = MIN_LEVEL;
        for (int lvl = MIN_LEVEL; lvl <= MAX_LEVEL; lvl++) {
            int i = lvl - 1;
            boolean ok = switch (rule) {
                case SURVIVED_DEATHS -> survivedDeaths >= requiredDeaths[i];
                case PLAYER_XP -> playerXpLevel >= requiredXpLevel[i];
                case PLAY_TIME -> playMinutes >= requiredPlayMinutes[i];
            };
            if (ok) result = lvl; else break; // seuils croissants : on s'arrête au premier non atteint
        }
        return result;
    }

    /** Statistiques d'un niveau (borné). */
    public LevelStats statsOf(int level) {
        return stats[Math.max(MIN_LEVEL, Math.min(MAX_LEVEL, level)) - 1];
    }

    // ------------------------------------------------------------------ Parsing / sérialisation

    /** Valeurs par défaut équilibrées : {protection min, rayon, % XP, slots mods}. */
    private static final int[][] DEF = {
            {30, 4, 40, 0},   // niveau 1
            {45, 6, 55, 2},   // niveau 2
            {60, 8, 70, 4},   // niveau 3
            {90, 10, 85, 6},  // niveau 4
            {120, 12, 100, 9} // niveau 5
    };
    private static final int[] DEF_DEATHS = {0, 3, 8, 15, 30};
    private static final int[] DEF_XP = {0, 10, 20, 30, 40};
    private static final int[] DEF_MINUTES = {0, 120, 600, 1800, 3600};

    /**
     * Table active. DOIT rester déclarée APRÈS DEF/DEF_DEATHS/DEF_XP/DEF_MINUTES : l'initialiseur appelle
     * {@code defaults()} → {@code parse()}, qui lit ces tableaux (ordre textuel = ordre d'initialisation).
     */
    private static volatile GraveLevels current = defaults();

    /** Parse la table ; null ou entrée manquante/invalide => défaut. Garantit des seuils croissants. */
    static GraveLevels parse(JsonObject root) {
        GraveLevels t = new GraveLevels();
        JsonArray arr = null;
        if (root != null) {
            JsonElement e = root.get("levels");
            if (e != null && e.isJsonArray()) arr = e.getAsJsonArray();
            else if (e != null) ConfigLoader.LOGGER.warn("'levels' doit être un tableau, défauts utilisés.");
        }
        for (int lvl = MIN_LEVEL; lvl <= MAX_LEVEL; lvl++) {
            int i = lvl - 1;
            JsonObject o = findEntry(arr, lvl);
            t.stats[i] = new LevelStats(lvl,
                    ConfigLoader.readInt(o, "protectionMinutes", DEF[i][0], 0, 10080),
                    ConfigLoader.readInt(o, "safetyRadius", DEF[i][1], 1, 32),
                    ConfigLoader.readInt(o, "xpKeptPercent", DEF[i][2], 0, 100),
                    ConfigLoader.readInt(o, "modSlots", DEF[i][3], 0, 64),
                    ConfigLoader.readString(o, "particle", DEFAULT_PARTICLE));
            t.requiredDeaths[i] = ConfigLoader.readInt(o, "requiredDeaths", DEF_DEATHS[i], 0, 1_000_000);
            t.requiredXpLevel[i] = ConfigLoader.readInt(o, "requiredXpLevel", DEF_XP[i], 0, 100_000);
            t.requiredPlayMinutes[i] = ConfigLoader.readInt(o, "requiredPlayMinutes", DEF_MINUTES[i], 0, Integer.MAX_VALUE);
        }
        // Niveau 1 toujours atteignable ; seuils forcés croissants (sinon la progression serait incohérente).
        t.requiredDeaths[0] = 0;
        t.requiredXpLevel[0] = 0;
        t.requiredPlayMinutes[0] = 0;
        for (int i = 1; i < MAX_LEVEL; i++) {
            t.requiredDeaths[i] = Math.max(t.requiredDeaths[i], t.requiredDeaths[i - 1]);
            t.requiredXpLevel[i] = Math.max(t.requiredXpLevel[i], t.requiredXpLevel[i - 1]);
            t.requiredPlayMinutes[i] = Math.max(t.requiredPlayMinutes[i], t.requiredPlayMinutes[i - 1]);
        }
        return t;
    }

    /** Cherche l'entrée du niveau {@code lvl} dans le tableau (champ "level"), sinon null. */
    private static JsonObject findEntry(JsonArray arr, int lvl) {
        if (arr == null) return null;
        for (JsonElement el : arr) {
            if (el != null && el.isJsonObject()) {
                JsonObject o = el.getAsJsonObject();
                if (ConfigLoader.readInt(o, "level", -1, -1, 1000) == lvl) return o;
            }
        }
        return null;
    }

    /** Sérialise la table au format fichier. */
    String toJson() {
        JsonObject root = new JsonObject();
        root.addProperty("version", FORMAT_VERSION);
        JsonArray arr = new JsonArray();
        for (int i = 0; i < MAX_LEVEL; i++) {
            LevelStats s = stats[i];
            JsonObject o = new JsonObject();
            o.addProperty("level", s.level());
            o.addProperty("protectionMinutes", s.protectionMinutes());
            o.addProperty("safetyRadius", s.safetyRadius());
            o.addProperty("xpKeptPercent", s.xpKeptPercent());
            o.addProperty("modSlots", s.modSlots());
            o.addProperty("particle", s.particle());
            o.addProperty("requiredDeaths", requiredDeaths[i]);
            o.addProperty("requiredXpLevel", requiredXpLevel[i]);
            o.addProperty("requiredPlayMinutes", requiredPlayMinutes[i]);
            arr.add(o);
        }
        root.add("levels", arr);
        return GSON.toJson(root);
    }

    @Override
    public String toString() {
        return "GraveLevels" + Arrays.toString(stats);
    }
}
