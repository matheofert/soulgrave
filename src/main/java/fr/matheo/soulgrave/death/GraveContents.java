package fr.matheo.soulgrave.death;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.world.item.ItemStack;

/**
 * Contenu d'une tombe : objets (avec leur emplacement d'origine) et XP.
 * L'emplacement permet de tout remettre à sa place à la récupération, armure comprise.
 *
 * @param entries objets non vides
 * @param xp      points d'expérience
 */
public record GraveContents(List<Entry> entries, int xp) {

    /** Emplacement des objets sans place connue dans l'inventaire vanilla (inventaires de mods). */
    public static final int NO_SLOT = -1;

    public static final GraveContents EMPTY = new GraveContents(List.of(), 0);

    public static final Codec<GraveContents> CODEC = RecordCodecBuilder.create(i -> i.group(
            Entry.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(GraveContents::entries),
            Codec.INT.optionalFieldOf("xp", 0).forGetter(GraveContents::xp)
    ).apply(i, GraveContents::new));

    public GraveContents {
        entries = List.copyOf(entries);
        xp = Math.max(0, xp);
    }

    public boolean isEmpty() {
        return entries.isEmpty() && xp == 0;
    }

    /** Copie des piles, sans les emplacements. */
    public List<ItemStack> copyStacks() {
        List<ItemStack> out = new ArrayList<>(entries.size());
        for (Entry entry : entries) {
            out.add(entry.stack().copy());
        }
        return out;
    }

    /**
     * Une pile et son emplacement dans l'inventaire du joueur.
     *
     * @param slot  index vanilla (0-35 sac, puis armure, main secondaire...) ou {@link #NO_SLOT}
     * @param stack pile complète, composants inclus
     */
    public record Entry(int slot, ItemStack stack) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("slot", NO_SLOT).forGetter(Entry::slot),
                ItemStack.OPTIONAL_CODEC.fieldOf("stack").forGetter(Entry::stack)
        ).apply(i, Entry::new));
    }
}
