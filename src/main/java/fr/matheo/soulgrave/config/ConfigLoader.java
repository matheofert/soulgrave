package fr.matheo.soulgrave.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Utilitaires de lecture JSON tolérante, SANS dépendance Minecraft (testable).
 * Chaque lecteur borne la valeur et journalise un avertissement si elle est invalide : jamais d'exception.
 */
final class ConfigLoader {
    static final Logger LOGGER = LoggerFactory.getLogger("soulgrave/config");

    private ConfigLoader() {}

    /** Lit et parse un fichier JSON objet ; renvoie null (et journalise) si absent, illisible ou invalide. */
    static JsonObject readObject(Path path) {
        if (path == null || !Files.isRegularFile(path)) return null;
        try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement el = JsonParser.parseReader(r);
            if (el != null && el.isJsonObject()) return el.getAsJsonObject();
            LOGGER.warn("{} : la racine n'est pas un objet JSON, valeurs par défaut utilisées.", path);
        } catch (Exception e) { // JsonParseException, IOException, etc. : on ne plante jamais
            LOGGER.warn("{} illisible ({}), valeurs par défaut utilisées.", path, e.toString());
        }
        return null;
    }

    /** Écriture atomique (fichier temporaire puis déplacement) ; échec = simple avertissement. */
    static void writeAtomic(Path path, String content) {
        try {
            Path parent = path.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(tmp, content, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicFail) { // certains systèmes de fichiers refusent ATOMIC_MOVE
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception e) {
            LOGGER.warn("Impossible d'écrire {} : {}", path, e.toString());
        }
    }

    /** Entier borné [min,max] ; valeur absente => défaut (silencieux) ; type invalide => défaut + avertissement. */
    static int readInt(JsonObject o, String key, int def, int min, int max) {
        JsonElement e = o == null ? null : o.get(key);
        if (e == null || e.isJsonNull()) return def;
        try {
            if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) throw new NumberFormatException("pas un nombre");
            double d = e.getAsDouble();
            if (Double.isNaN(d)) throw new NumberFormatException("NaN");
            long v = Math.round(d);
            int clamped = (int) Math.max(min, Math.min(max, v));
            if (clamped != v) LOGGER.warn("Valeur '{}'={} hors bornes [{},{}] => {}", key, v, min, max, clamped);
            return clamped;
        } catch (Exception ex) {
            LOGGER.warn("Valeur invalide pour '{}' ({}), défaut {} utilisé.", key, e, def);
            return def;
        }
    }

    static boolean readBool(JsonObject o, String key, boolean def) {
        JsonElement e = o == null ? null : o.get(key);
        if (e == null || e.isJsonNull()) return def;
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean()) return e.getAsBoolean();
        LOGGER.warn("Valeur invalide pour '{}' ({}), défaut {} utilisé.", key, e, def);
        return def;
    }

    static String readString(JsonObject o, String key, String def) {
        JsonElement e = o == null ? null : o.get(key);
        if (e == null || e.isJsonNull()) return def;
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            String s = e.getAsString().trim();
            return s.isEmpty() ? def : s;
        }
        LOGGER.warn("Valeur invalide pour '{}' ({}), défaut '{}' utilisé.", key, e, def);
        return def;
    }
}
