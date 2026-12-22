package fr.matheo.soulgrave.item;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.Level;

/**
 * {@link KeyBinding#opens} est une décision pure, MAIS le record charge des classes Minecraft (codecs, GlobalPos,
 * DataComponentType) dès son initialisation statique : on amorce donc le bootstrap vanilla (fourni par
 * fabric-loader-junit). Aucune partie de monde n'est créée.
 */
class KeyBindingTest {

    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
    private static final UUID GRAVE = UUID.fromString("00000000-0000-0000-0000-0000000000b1");
    private static final UUID GRAVE_2 = UUID.fromString("00000000-0000-0000-0000-0000000000b2");
    private static final BlockPos POS = new BlockPos(10, 64, -3);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void cleVierge_neRienOuvre() {
        assertTrue(KeyBinding.EMPTY.isBlank());
        assertFalse(KeyBinding.EMPTY.opens(GRAVE, OWNER, POS));
    }

    @Test
    void cleDePropriétaire_ouvreToutesSesTombesMaisPasCellesDesAutres() {
        KeyBinding key = KeyBinding.forOwner(OWNER);
        assertFalse(key.isBlank());
        assertTrue(key.opens(GRAVE, OWNER, POS));
        assertTrue(key.opens(GRAVE_2, OWNER, new BlockPos(0, 0, 0)));
        assertFalse(key.opens(GRAVE, OTHER, POS));
    }

    @Test
    void cleDeTombe_neLiqueQueCetteTombe() {
        KeyBinding key = KeyBinding.forGrave(OWNER, GRAVE, GlobalPos.of(Level.OVERWORLD, POS));
        assertTrue(key.opens(GRAVE, OWNER, POS));
        assertFalse(key.opens(GRAVE_2, OWNER, POS), "autre tombe du même propriétaire : refusé (graveId prime)");
        assertFalse(key.opens(GRAVE, OWNER, POS.above()), "mauvaise position : refusé");
    }

    @Test
    void cleDeTombeSansPosition_seFieAuGraveId() {
        KeyBinding key = new KeyBinding(Optional.of(OWNER), Optional.of(GRAVE), Optional.empty());
        assertTrue(key.opens(GRAVE, OWNER, POS));
        assertTrue(key.opens(GRAVE, OWNER, POS.east(50)));
        assertFalse(key.opens(GRAVE_2, OWNER, POS));
    }
}
