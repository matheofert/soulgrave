package fr.matheo.soulgrave.block;

import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Propriété d'état {@code level} (1..5) du bloc de tombe : choisit le modèle affiché. */
public final class GraveLevelProperty {
    public static final int MIN = 1;
    public static final int MAX = 5;

    public static final IntegerProperty LEVEL = IntegerProperty.create("level", MIN, MAX);

    private GraveLevelProperty() {}

    /** Ramène un niveau quelconque (config, ancienne sauvegarde) dans l'intervalle accepté par la propriété. */
    public static int clamp(int level) {
        return Mth.clamp(level, MIN, MAX);
    }
}
