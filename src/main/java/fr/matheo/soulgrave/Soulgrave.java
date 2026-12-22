package fr.matheo.soulgrave;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import fr.matheo.soulgrave.block.GraveInteractions;
import fr.matheo.soulgrave.command.ModCommands;
import fr.matheo.soulgrave.config.SoulgraveConfig;
import fr.matheo.soulgrave.death.DeathHandler;
import fr.matheo.soulgrave.network.ModNetwork;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

/** Point d'entrée commun (client et serveur dédié). */
public final class Soulgrave implements ModInitializer {
    public static final String MOD_ID = "soulgrave";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        // L'ordre compte : la config est lue par les registres et les gestionnaires qui suivent.
        SoulgraveConfig.load(FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json"));
        ModRegistries.register();
        ModNetwork.registerPayloads();
        DeathHandler.register();
        ModCommands.register();
        GraveInteractions.register();
        LOGGER.info("Soulgrave prêt.");
    }

    /** Identifiant dans l'espace de noms du mod. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
