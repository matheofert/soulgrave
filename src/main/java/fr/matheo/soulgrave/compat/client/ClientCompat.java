package fr.matheo.soulgrave.compat.client;

import net.minecraft.client.particle.EndRodParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.item.Item;

/** Différences de version CÔTÉ CLIENT UNIQUEMENT (ne jamais charger depuis un serveur dédié). */
public final class ClientCompat {

    private ClientCompat() {}

    /** Affiche une particule avec le comportement vanilla de la baguette de l'End (montée lente, fondu). */
    public static void registerRisingParticle(SimpleParticleType type) {
        //? if >=26.1 {
        net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance().register(type, EndRodParticle.Provider::new);
        //?} else {
        /*net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance().register(type, EndRodParticle.Provider::new);
        *///?}
    }

    /**
     * Fait tourner l'aiguille d'une boussole vers sa cible. Depuis 1.21.4 tout est dans {@code items/<id>.json} ;
     * avant, le prédicat « angle » n'existe que pour la boussole vanilla et doit être déclaré pour chaque autre objet.
     */
    public static void registerCompassNeedle(Item compass) {
        //? if <1.21.4 {
        /*net.minecraft.client.renderer.item.ItemProperties.register(compass,
                net.minecraft.resources.ResourceLocation.withDefaultNamespace("angle"),
                new net.minecraft.client.renderer.item.CompassItemPropertyFunction((level, stack, entity) -> {
                    net.minecraft.world.item.component.LodestoneTracker tracker =
                            stack.get(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER);
                    return tracker == null ? null : tracker.target().orElse(null);
                }));
        *///?}
    }
}
