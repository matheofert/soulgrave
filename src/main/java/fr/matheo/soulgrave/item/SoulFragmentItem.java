package fr.matheo.soulgrave.item;

import net.minecraft.world.item.Item;

/**
 * Fragment d'âme : simple ingrédient de craft (clé, boussole, tablette — recettes en JSON, lot D).
 * Classe dédiée uniquement pour pouvoir lui ajouter un comportement plus tard sans changer l'identifiant.
 */
public class SoulFragmentItem extends Item {

    public SoulFragmentItem(Properties properties) {
        super(properties);
    }
}
