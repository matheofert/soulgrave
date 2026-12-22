package fr.matheo.soulgrave.death.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.matheo.soulgrave.config.SoulgraveConfig;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Données persistantes : points de mort de chaque joueur + compteur de morts survivables.
 * Stockées dans le stockage de données de l'Overworld (une seule instance pour tout le serveur).
 * Format versionné ({@link #FORMAT_VERSION}) pour les migrations futures.
 * Toutes les méthodes sont à appeler depuis le thread serveur.
 */
public final class DeathPointsData extends SavedData {
    /** Version actuelle du format de sauvegarde. */
    public static final int FORMAT_VERSION = 1;
    /** Identifiant du fichier de données (26.1+ : {@code Identifier}, résolu dans le dossier data). */
    public static final Identifier ID = Identifier.fromNamespaceAndPath("soulgrave", "death_points");

    /** Entrée de sauvegarde : un joueur, son compteur et ses points (du plus ancien au plus récent). */
    record PlayerEntry(UUID owner, int deaths, List<DeathPoint> points) {
        static final Codec<PlayerEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(PlayerEntry::owner),
                Codec.INT.optionalFieldOf("deaths", 0).forGetter(PlayerEntry::deaths),
                DeathPoint.CODEC.listOf().optionalFieldOf("points", List.of()).forGetter(PlayerEntry::points)
        ).apply(i, PlayerEntry::new));
    }

    /** Codec complet avec champ de version. */
    public static final Codec<DeathPointsData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("version", FORMAT_VERSION).forGetter(d -> d.version),
            PlayerEntry.CODEC.listOf().optionalFieldOf("players", List.of()).forGetter(DeathPointsData::toEntries)
    ).apply(i, DeathPointsData::new));

    /** Type de donnée sauvegardée. DataFixTypes null = pas de datafixer (mod) — voir docs/API_A_VERIFIER.md. */
    public static final SavedDataType<DeathPointsData> TYPE = new SavedDataType<>(
            ID, DeathPointsData::new, CODEC, null);

    private int version = FORMAT_VERSION;
    /** Points par joueur, du plus ancien (index 0) au plus récent. */
    private final Map<UUID, List<DeathPoint>> points = new HashMap<>();
    private final Map<UUID, Integer> deaths = new HashMap<>();

    /** Constructeur vide (nouvelle sauvegarde). */
    public DeathPointsData() {}

    /** Constructeur de désérialisation ; tolère des données incohérentes sans lever d'exception. */
    private DeathPointsData(int version, List<PlayerEntry> entries) {
        // Une version FUTURE est lue au mieux (champs inconnus ignorés) et ré-écrite avec notre version.
        this.version = FORMAT_VERSION;
        for (PlayerEntry e : entries) {
            if (e == null) continue;
            deaths.put(e.owner(), Math.max(0, e.deaths()));
            points.put(e.owner(), new ArrayList<>(e.points()));
        }
    }

    /** Récupère l'instance (créée si absente) depuis le stockage de l'Overworld. */
    public static DeathPointsData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** Sérialisation : tous les joueurs ayant un compteur ou des points. */
    private List<PlayerEntry> toEntries() {
        Map<UUID, PlayerEntry> out = new HashMap<>();
        for (Map.Entry<UUID, List<DeathPoint>> e : points.entrySet()) {
            out.put(e.getKey(), new PlayerEntry(e.getKey(), deaths.getOrDefault(e.getKey(), 0), List.copyOf(e.getValue())));
        }
        for (Map.Entry<UUID, Integer> e : deaths.entrySet()) {
            out.putIfAbsent(e.getKey(), new PlayerEntry(e.getKey(), e.getValue(), List.of()));
        }
        return new ArrayList<>(out.values());
    }

    /**
     * Ajoute un point de mort. Si le maximum configuré est dépassé, on supprime d'abord les plus anciens
     * déjà récupérés, puis (à défaut) les plus anciens tout court. Une tombe non récupérée dont le point est
     * oublié existe toujours dans le monde : seul son suivi est perdu.
     */
    public void add(UUID owner, DeathPoint p) {
        List<DeathPoint> list = points.computeIfAbsent(owner, k -> new ArrayList<>());
        list.removeIf(x -> x.graveId().equals(p.graveId())); // idempotent si ré-appelé avec la même tombe
        list.add(p);
        trim(list, SoulgraveConfig.get().maxDeathPoints());
        setDirty();
    }

    /** Réduit la liste à {@code max} entrées (FIFO, récupérées d'abord). Logique isolée, testable. */
    static void trim(List<DeathPoint> list, int max) {
        int limit = Math.max(1, max);
        while (list.size() > limit) {
            int victim = 0; // à défaut : le plus ancien
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).collected()) { victim = i; break; } // le plus ancien déjà récupéré
            }
            list.remove(victim);
        }
    }

    /** Points du joueur, le plus récent en premier (copie non modifiable). */
    public List<DeathPoint> list(UUID owner) {
        List<DeathPoint> list = points.get(owner);
        if (list == null || list.isEmpty()) return List.of();
        List<DeathPoint> copy = new ArrayList<>(list);
        Collections.reverse(copy);
        return Collections.unmodifiableList(copy);
    }

    /** Dernier point non récupéré (le plus récent). */
    public Optional<DeathPoint> latest(UUID owner) {
        List<DeathPoint> list = points.get(owner);
        if (list == null) return Optional.empty();
        for (int i = list.size() - 1; i >= 0; i--) {
            if (!list.get(i).collected()) return Optional.of(list.get(i));
        }
        return Optional.empty();
    }

    /** Marque une tombe comme récupérée (sans effet si inconnue). */
    public void markCollected(UUID owner, UUID graveId) {
        List<DeathPoint> list = points.get(owner);
        if (list == null) return;
        for (int i = 0; i < list.size(); i++) {
            DeathPoint p = list.get(i);
            if (p.graveId().equals(graveId) && !p.collected()) {
                list.set(i, p.withCollected(true));
                setDirty();
            }
        }
    }

    /** Nombre de morts survivables (persistant) pour la progression des niveaux. */
    public int survivedDeaths(UUID owner) {
        return deaths.getOrDefault(owner, 0);
    }

    /** Incrémente le compteur de morts (saturé à Integer.MAX_VALUE). */
    public void incrementDeaths(UUID owner) {
        deaths.merge(owner, 1, (a, b) -> a == Integer.MAX_VALUE ? a : a + b);
        setDirty();
    }

    /** Administration : efface les points d'un joueur (le compteur est conservé). Renvoie le nombre supprimé. */
    public int clearPoints(UUID owner) {
        List<DeathPoint> removed = points.remove(owner);
        if (removed == null || removed.isEmpty()) return 0;
        setDirty();
        return removed.size();
    }

    /** Version du format chargé (pour diagnostic). */
    public int version() { return version; }
}
