package fr.matheo.soulgrave.compat;

import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/** Joueurs : messages, droits, connexion, réapparition, téléportation. */
public final class Players {

    private Players() {}

    /** Joueur qui rejoint le serveur, données déjà chargées. */
    public static void onJoin(Consumer<ServerPlayer> action) {
        //? if >=1.21.5 {
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.JOIN.register(action::accept);
        //?} else {
        /*net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> action.accept(handler.player));
        *///?}
    }

    /** Monde du joueur, avec son type serveur. */
    public static ServerLevel level(ServerPlayer player) {
        //? if >=1.21.6 {
        return player.level();
        //?} else {
        /*return player.serverLevel();
        *///?}
    }

    /** Pseudo du compte. */
    public static String name(Player player) {
        //? if >=1.21.9 {
        return player.getGameProfile().name();
        //?} else {
        /*return player.getGameProfile().getName();
        *///?}
    }

    // ------------------------------------------------------------------ Messages

    /** Message au-dessus de la barre d'action. */
    public static void overlay(Player player, Component message) {
        //? if >=26.1 {
        player.sendOverlayMessage(message);
        //?} else {
        /*player.displayClientMessage(message, true);
        *///?}
    }

    /** Message dans le chat, utilisable aussi sur le joueur local d'un client. */
    public static void chat(Player player, Component message) {
        //? if >=26.1 {
        player.sendSystemMessage(message);
        //?} else {
        /*player.displayClientMessage(message, false);
        *///?}
    }

    // ------------------------------------------------------------------ Droits

    /** Le joueur est-il opérateur de niveau 2 ou plus ? */
    public static boolean isOperator(Player player) {
        //? if >=1.21.11 {
        return player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
        //?} else {
        /*return player.hasPermissions(2);
        *///?}
    }

    /** Condition des commandes réservées aux opérateurs de niveau 2. */
    public static Predicate<CommandSourceStack> operatorCommand() {
        //? if >=1.21.11 {
        return net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
        //?} else {
        /*return source -> source.hasPermission(2);
        *///?}
    }

    // ------------------------------------------------------------------ Mort et réapparition

    /**
     * Ferme le menu ouvert côté serveur : l'objet tenu par le curseur et la grille de craft retournent dans
     * l'inventaire, l'écran de mort du client reste ouvert.
     */
    public static void closeMenu(ServerPlayer player) {
        // 1.21.1 jette ces objets au sol si le joueur est déjà mort (perdus dans la lave ou le vide) au lieu de les
        // rendre : on le présente vivant le temps de l'appel. Le client ne reçoit que la valeur finale.
        //? if >=1.21.4 {
        player.doCloseContainer();
        //?} else {
        /*float health = player.getHealth();
        try {
            player.setHealth(1.0F);
            player.doCloseContainer();
        } finally {
            player.setHealth(health);
        }
        *///?}
    }

    /** Point de réapparition choisi par le joueur (lit, ancre) ; vide s'il n'en a pas. */
    public static Optional<GlobalPos> respawnPoint(ServerPlayer player) {
        //? if >=1.21.9 {
        ServerPlayer.RespawnConfig config = player.getRespawnConfig();
        return config == null ? Optional.empty()
                : Optional.of(GlobalPos.of(config.respawnData().dimension(), config.respawnData().pos()));
        //?} else if >=1.21.5 {
        /*ServerPlayer.RespawnConfig config = player.getRespawnConfig();
        return config == null ? Optional.empty() : Optional.of(GlobalPos.of(config.dimension(), config.pos()));
        *///?} else {
        /*net.minecraft.core.BlockPos pos = player.getRespawnPosition();
        return pos == null ? Optional.empty() : Optional.of(GlobalPos.of(player.getRespawnDimension(), pos));
        *///?}
    }

    /** Téléporte le joueur, changement de dimension compris, en gardant son regard. */
    public static void teleport(ServerPlayer player, ServerLevel target, double x, double y, double z) {
        //? if >=1.21.2 {
        player.teleportTo(target, x, y, z, Set.of(), player.getYRot(), player.getXRot(), true);
        //?} else {
        /*player.teleportTo(target, x, y, z, Set.of(), player.getYRot(), player.getXRot());
        *///?}
    }

    /** Effet de vitesse (renommé en 1.21.5). */
    public static Holder<MobEffect> speedEffect() {
        //? if >=1.21.5 {
        return MobEffects.SPEED;
        //?} else {
        /*return MobEffects.MOVEMENT_SPEED;
        *///?}
    }
}
