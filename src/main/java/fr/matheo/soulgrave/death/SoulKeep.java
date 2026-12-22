package fr.matheo.soulgrave.death;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import fr.matheo.soulgrave.Soulgrave;
import fr.matheo.soulgrave.compat.Ids;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

/**
 * Ce qu'un joueur mort récupérera en réapparaissant : objets liés à l'âme, XP du Siphon, Pas d'ombre.
 * <p>
 * Attaché au joueur et SAUVEGARDÉ avec lui : une déconnexion ou un arrêt du serveur sur l'écran de mort
 * ne fait rien perdre (une simple {@code Map} en mémoire ne survivrait pas au redémarrage).
 *
 * @param dataVersion version du format
 * @param items       objets liés à l'âme, avec leur emplacement d'origine
 * @param xp          points d'XP rendus par le Siphon magique
 * @param shadowStep  niveau de Pas d'ombre à appliquer (0 = aucun)
 */
public record SoulKeep(int dataVersion, List<GraveContents.Entry> items, int xp, int shadowStep) {
    public static final int DATA_VERSION = 1;

    public static final Codec<SoulKeep> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("dataVersion", DATA_VERSION).forGetter(SoulKeep::dataVersion),
            GraveContents.Entry.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(SoulKeep::items),
            Codec.INT.optionalFieldOf("xp", 0).forGetter(SoulKeep::xp),
            Codec.INT.optionalFieldOf("shadowStep", 0).forGetter(SoulKeep::shadowStep)
    ).apply(i, SoulKeep::new));

    private static final String ID = "soul_keep";

    /** Pas de {@code copyOnDeath} : le transfert est fait à la main dans {@link DeathHandler}, une seule fois. */
    public static final AttachmentType<SoulKeep> TYPE =
            AttachmentRegistry.create(Ids.mod(ID), builder -> builder.persistent(CODEC));

    public SoulKeep {
        items = List.copyOf(items);
    }

    public SoulKeep(List<GraveContents.Entry> items, int xp, int shadowStep) {
        this(DATA_VERSION, items, xp, shadowStep);
    }

    public boolean isEmpty() {
        return items.isEmpty() && xp <= 0 && shadowStep <= 0;
    }

    /** Fusionne avec une réserve antérieure non encore rendue (deux morts rapprochées). */
    public SoulKeep mergedWith(SoulKeep older) {
        if (older == null || older.isEmpty()) {
            return this;
        }
        List<GraveContents.Entry> all = new ArrayList<>(older.items);
        all.addAll(items);
        return new SoulKeep(all, older.xp + xp, Math.max(older.shadowStep, shadowStep));
    }

    /** Copie avec d'autres objets (ceux qui restent à rendre). */
    public SoulKeep withItems(List<GraveContents.Entry> remaining) {
        return new SoulKeep(remaining, xp, shadowStep);
    }

    /** Force le chargement de la classe, donc l'enregistrement du type, pendant l'initialisation. */
    static void register() {
        Soulgrave.LOGGER.debug("Réserve d'âme enregistrée : {}:{}", Soulgrave.MOD_ID, ID);
    }
}
