package fr.matheo.soulgrave.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fr.matheo.soulgrave.death.DeathHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * SEUL mixin du mod. Justification : aucun événement Fabric ne tombe au bon moment pour un joueur.
 * <ul>
 *   <li>{@code ServerLivingEntityEvents.ALLOW_DEATH} est appelé AVANT le totem d'immortalité et reste annulable
 *       par un autre mod : on viderait l'inventaire d'un joueur qui ne meurt pas ;</li>
 *   <li>{@code ServerLivingEntityEvents.AFTER_DEATH} est injecté à la FIN de {@code ServerPlayer.die} :
 *       l'inventaire est déjà éparpillé au sol.</li>
 * </ul>
 * Le début de {@code dropAllDeathLoot} se situe exactement entre les deux : mort certaine, rien encore déposé.
 * Priorité basse : on passe avant les mods qui déposent leur propre inventaire au même endroit.
 * <p>
 * Aucune variante par version : {@code dropAllDeathLoot(ServerLevel, DamageSource)} est identique de 1.21.1 à 26.3
 * (voir docs/MULTIVERSION_CODE.md).
 */
@Mixin(value = LivingEntity.class, priority = 500)
abstract class LivingEntityDeathLootMixin {

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
    private void soulgrave$createGrave(ServerLevel level, DamageSource source, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            DeathHandler.onPlayerDeathLoot(player, level);
        }
    }
}
