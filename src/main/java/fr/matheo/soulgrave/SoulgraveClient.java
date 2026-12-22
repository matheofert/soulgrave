package fr.matheo.soulgrave;

import fr.matheo.soulgrave.network.client.ClientReceivers;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.particle.EndRodParticle;

/** Point d'entrée client : affichage uniquement, aucune règle de jeu. Jamais chargé sur un serveur dédié. */
public final class SoulgraveClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientReceivers.register();
        // Comportement vanilla (montée lente, fondu) appliqué à notre texture provisoire.
        ParticleProviderRegistry.getInstance().register(ModRegistries.GRAVE_AMBIENT, EndRodParticle.Provider::new);
    }
}
