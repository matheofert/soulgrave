package fr.matheo.soulgrave.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.matheo.soulgrave.config.GraveLevels;
import fr.matheo.soulgrave.config.SoulgraveConfig;
import fr.matheo.soulgrave.death.data.DeathPoint;
import fr.matheo.soulgrave.death.data.DeathPointsData;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.stats.Stats;

import java.util.List;
import java.util.Optional;

/**
 * Commandes {@code /tombe}.
 * <ul>
 *   <li>{@code /tombe liste} : ses points de mort (tous joueurs)</li>
 *   <li>{@code /tombe retour} : coordonnées de la dernière tombe non récupérée (tous joueurs)</li>
 *   <li>{@code /tombe admin liste|niveau|reset <joueur>} et {@code /tombe admin reload} : niveau opérateur 2</li>
 * </ul>
 * Tous les messages passent par {@link Component#translatable} (clés {@code soulgrave.command.*}).
 * Le client n'a pas besoin du mod : un client vanilla affiche la clé brute seulement si la langue manque,
 * d'où la nécessité de fournir les traductions côté serveur/mod (lot D).
 */
public final class ModCommands {
    /** Niveau d'opérateur requis pour les sous-commandes d'administration. */
    public static final int ADMIN_LEVEL = 2;

    private ModCommands() {}

    /** Enregistre les commandes (appelé par {@code Soulgrave.onInitialize}). */
    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> build(dispatcher));
    }

    /** Construit l'arbre de commandes. */
    private static void build(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("tombe")
                .then(Commands.literal("liste").executes(ModCommands::listSelf))
                .then(Commands.literal("retour").executes(ModCommands::backSelf))
                .then(Commands.literal("admin")
                        // API À VÉRIFIER : Commands.hasPermission(LEVEL_GAMEMASTERS) (1.21.11+) ; ancienne forme : src -> src.hasPermission(2)
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("liste")
                                .then(Commands.argument("joueur", EntityArgument.player()).executes(ModCommands::adminList)))
                        .then(Commands.literal("niveau")
                                .then(Commands.argument("joueur", EntityArgument.player()).executes(ModCommands::adminLevel)))
                        .then(Commands.literal("reset")
                                .then(Commands.argument("joueur", EntityArgument.player()).executes(ModCommands::adminReset)))
                        .then(Commands.literal("reload").executes(ModCommands::adminReload))));
    }

    // ------------------------------------------------------------------ /tombe liste | retour

    private static int listSelf(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        return sendList(ctx.getSource(), player, false);
    }

    private static int backSelf(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        Optional<DeathPoint> latest = DeathPointsData.get(src.getServer()).latest(player.getUUID());
        if (latest.isEmpty()) {
            src.sendFailure(Component.translatable("soulgrave.command.back.none"));
            return 0;
        }
        DeathPoint p = latest.get();
        src.sendSuccess(() -> Component.translatable("soulgrave.command.back.header"), false);
        src.sendSuccess(() -> describe(p, player, 1), false);
        return 1;
    }

    // ------------------------------------------------------------------ /tombe admin ...

    private static int adminList(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "joueur");
        return sendList(ctx.getSource(), target, true);
    }

    private static int adminLevel(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer target = EntityArgument.getPlayer(ctx, "joueur");
        int deaths = DeathPointsData.get(src.getServer()).survivedDeaths(target.getUUID());
        // API À VÉRIFIER : Stats.PLAY_TIME (anciennement PLAY_ONE_MINUTE) ; getStats().getValue(Stat)
        long playTicks = target.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
        int level = GraveLevels.levelFor(deaths, target.experienceLevel, playTicks);
        src.sendSuccess(() -> Component.translatable("soulgrave.command.admin.level",
                target.getDisplayName(), level, deaths, target.experienceLevel,
                Component.translatable("soulgrave.rule." + SoulgraveConfig.get().levelRule().name().toLowerCase(java.util.Locale.ROOT))), false);
        return level;
    }

    private static int adminReset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer target = EntityArgument.getPlayer(ctx, "joueur");
        int removed = DeathPointsData.get(src.getServer()).clearPoints(target.getUUID());
        src.sendSuccess(() -> Component.translatable("soulgrave.command.admin.reset", removed, target.getDisplayName()), true);
        return removed;
    }

    private static int adminReload(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        try {
            // Recharge soulgrave.json ET soulgrave_levels.json (voir SoulgraveConfig.load) ; jamais d'exception.
            SoulgraveConfig.load(FabricLoader.getInstance().getConfigDir().resolve("soulgrave.json"));
            src.sendSuccess(() -> Component.translatable("soulgrave.command.admin.reload"), true);
            return 1;
        } catch (Throwable t) { // filet de sécurité : on garde l'ancienne config
            src.sendFailure(Component.translatable("soulgrave.command.admin.reload_failed"));
            return 0;
        }
    }

    // ------------------------------------------------------------------ Affichage

    /** Affiche la liste des points de mort de {@code target} à {@code src}. */
    private static int sendList(CommandSourceStack src, ServerPlayer target, boolean admin) {
        MinecraftServer server = src.getServer();
        List<DeathPoint> points = DeathPointsData.get(server).list(target.getUUID());
        if (points.isEmpty()) {
            src.sendFailure(Component.translatable(admin ? "soulgrave.command.admin.list.none" : "soulgrave.command.list.none",
                    target.getDisplayName()));
            return 0;
        }
        src.sendSuccess(() -> Component.translatable(admin ? "soulgrave.command.admin.list.header" : "soulgrave.command.list.header",
                points.size(), target.getDisplayName()), false);
        int index = 1;
        for (DeathPoint p : points) {
            final int n = index++;
            src.sendSuccess(() -> describe(p, target, n), false);
        }
        return points.size();
    }

    /**
     * Ligne décrivant un point : « #n [dimension] x y z — niveau L — (récupérée|à récupérer) — distance ».
     * La distance n'est indiquée que si le joueur est dans la même dimension.
     */
    private static Component describe(DeathPoint p, ServerPlayer viewer, int index) {
        Component status = Component.translatable(p.collected()
                ? "soulgrave.command.entry.collected" : "soulgrave.command.entry.pending");
        Component line = Component.translatable("soulgrave.command.entry",
                index, dimName(p.dimension()), p.pos().getX(), p.pos().getY(), p.pos().getZ(), p.level(), status);
        // API À VÉRIFIER : ServerPlayer.level().dimension() ; distance horizontale/verticale simple
        ResourceKey<Level> here = viewer.level().dimension();
        if (here.equals(p.dimension())) {
            long dist = Math.round(Math.sqrt(p.pos().distSqr(viewer.blockPosition())));
            return Component.empty().append(line).append(Component.translatable("soulgrave.command.entry.distance", dist));
        }
        return line;
    }

    /** Nom lisible d'une dimension (identifiant brut, p. ex. minecraft:overworld). */
    static String dimName(ResourceKey<Level> key) {
        // API À VÉRIFIER : ResourceKey#identifier() (anciennement location())
        return key.identifier().toString();
    }
}
