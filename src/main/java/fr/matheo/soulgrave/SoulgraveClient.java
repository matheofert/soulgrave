package fr.matheo.soulgrave;

import fr.matheo.soulgrave.compat.client.ClientCompat;
import fr.matheo.soulgrave.item.ItemRegistrar;
import fr.matheo.soulgrave.network.client.ClientReceivers;
import net.fabricmc.api.ClientModInitializer;

/** Point d'entrée client : affichage uniquement, aucune règle de jeu. Jamais chargé sur un serveur dédié. */
public final class SoulgraveClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientReceivers.register();
        // Comportement vanilla (montée lente, fondu) appliqué à notre texture provisoire.
        ClientCompat.registerRisingParticle(ModRegistries.GRAVE_AMBIENT);
        ClientCompat.registerCompassNeedle(ItemRegistrar.DEATH_COMPASS);
    }
}
