package fr.matheo.soulgrave.death;

import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Point d'extension pour les mods d'inventaire supplémentaire (sacs, bijoux...).
 * À enregistrer avec {@link GraveApi#register(ExtraInventoryProvider)}.
 */
public interface ExtraInventoryProvider {

    /** Objets que ce joueur perdrait à sa mort. Ne doit RIEN modifier : la tombe peut encore échouer. */
    List<ItemStack> collect(ServerPlayer p);

    /** Vide l'inventaire supplémentaire. Appelé une seule fois, après l'écriture de la tombe. */
    void clear(ServerPlayer p);
}
