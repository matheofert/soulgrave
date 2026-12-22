package fr.matheo.soulgrave.death;

import java.util.Optional;

import fr.matheo.soulgrave.compat.Players;
import fr.matheo.soulgrave.compat.Worlds;
import fr.matheo.soulgrave.config.SoulgraveConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/**
 * Relie {@link PlacementRules} (logique pure) au monde réel. Étapes, de la meilleure à la dernière :
 * <ol>
 *   <li>autour du point de mort, position valide la plus proche ;</li>
 *   <li>plus loin, de façon clairsemée (mort au-dessus du vide entre deux îles) ;</li>
 *   <li>dans l'End : la plateforme d'arrivée ;</li>
 *   <li>le point de réapparition du joueur, puis le spawn du monde.</li>
 * </ol>
 */
public final class GravePlacer {
    /** Rayon maximal exploré colonne par colonne : au-delà, le coût deviendrait visible en jeu. */
    private static final int DENSE_RADIUS_MAX = 16;
    private static final int SPARSE_RADIUS = 64;
    private static final int SPARSE_STEP = 3;
    /** Point d'arrivée dans l'End (plateforme d'obsidienne vanilla). */
    private static final BlockPos END_PLATFORM = new BlockPos(100, 50, 0);

    private GravePlacer() {}

    /**
     * Emplacement retenu.
     *
     * @param fallback vrai si la tombe n'est pas près du point de mort
     */
    public record Placement(ServerLevel level, BlockPos pos, boolean fallback) {}

    /** Cherche où poser la tombe de ce joueur ; vide seulement si aucun emplacement n'existe nulle part. */
    public static Optional<Placement> find(ServerPlayer player, ServerLevel level, int safetyRadius) {
        int radius = Math.min(DENSE_RADIUS_MAX, SoulgraveConfig.get().searchRadiusBase() + Math.max(0, safetyRadius));

        Optional<BlockPos> near = search(player, level, player.blockPosition(), radius, false);
        if (near.isPresent()) {
            return Optional.of(new Placement(level, near.get(), false));
        }
        if (level.dimension().equals(Level.END)) {
            Optional<BlockPos> platform = search(player, level, END_PLATFORM, radius, true);
            if (platform.isPresent()) {
                return Optional.of(new Placement(level, platform.get(), true));
            }
        }
        return findNearSpawn(player, level.getServer(), radius);
    }

    /** Point de réapparition du joueur (lit, ancre), puis spawn du monde. */
    private static Optional<Placement> findNearSpawn(ServerPlayer player, MinecraftServer server, int radius) {
        Optional<GlobalPos> respawn = Players.respawnPoint(player);
        if (respawn.isPresent()) {
            GlobalPos data = respawn.get();
            // null si la dimension du lit n'existe plus (datapack ou mod retiré).
            ServerLevel respawnLevel = server.getLevel(data.dimension());
            if (respawnLevel != null) {
                Optional<BlockPos> pos = search(player, respawnLevel, data.pos(), radius, true);
                if (pos.isPresent()) {
                    return Optional.of(new Placement(respawnLevel, pos.get(), true));
                }
            }
        }
        ServerLevel overworld = server.overworld();
        return search(player, overworld, Worlds.spawnPoint(overworld), radius, true)
                .map(pos -> new Placement(overworld, pos, true));
    }

    /**
     * @param loadChunks vrai pour charger les chunks nécessaires (spawn) ; faux pour se limiter à ceux déjà chargés
     *                   (autour du mort), afin de ne pas générer du terrain pendant une mort
     */
    private static Optional<BlockPos> search(ServerPlayer player, ServerLevel level, BlockPos center, int radius,
                                             boolean loadChunks) {
        int minY = Worlds.minY(level);
        int maxY = Worlds.maxY(level) - 1; // il faut une case libre au-dessus de la tombe
        // Nether : une mort sous le plafond de bedrock ne doit pas produire une tombe au-dessus du toit.
        if (level.dimensionType().hasCeiling()) {
            int roof = minY + level.dimensionType().logicalHeight();
            if (center.getY() < roof) {
                maxY = Math.min(maxY, roof - 2);
            }
        }
        PlacementRules.Spot start = new PlacementRules.Spot(center.getX(), center.getY(), center.getZ());
        PlacementRules.Probe probe = new LevelProbe(level, player, loadChunks);

        Optional<PlacementRules.Spot> spot = PlacementRules.findNearest(start, radius, minY, maxY, probe);
        if (spot.isEmpty()) {
            spot = PlacementRules.findSparse(start, radius + 1, SPARSE_RADIUS, SPARSE_STEP, minY, maxY, probe);
        }
        return spot.map(s -> new BlockPos(s.x(), s.y(), s.z()));
    }

    /** Lecture du monde pour l'algorithme pur. */
    private static final class LevelProbe implements PlacementRules.Probe {
        private final ServerLevel level;
        private final ServerPlayer player;
        private final boolean loadChunks;
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        private LevelProbe(ServerLevel level, ServerPlayer player, boolean loadChunks) {
            this.level = level;
            this.player = player;
            this.loadChunks = loadChunks;
        }

        @Override
        public boolean columnAllowed(int x, int z) {
            cursor.set(x, Worlds.minY(level), z);
            if (!loadChunks && !level.isLoaded(cursor)) {
                return false;
            }
            // Bordure du monde et protection du spawn : ailleurs, le joueur ne pourrait pas cliquer sur sa tombe.
            return level.mayInteract(player, cursor);
        }

        @Override
        public PlacementRules.Cell at(int x, int y, int z) {
            cursor.set(x, y, z);
            BlockState state = level.getBlockState(cursor);
            if (state.isAir()) {
                return PlacementRules.Cell.OPEN;
            }
            FluidState fluid = state.getFluidState();
            if (fluid.is(FluidTags.LAVA)) {
                return PlacementRules.Cell.LAVA;
            }
            if (state.canBeReplaced() && !state.hasBlockEntity()) {
                return fluid.isEmpty() ? PlacementRules.Cell.OPEN : PlacementRules.Cell.WATER;
            }
            // Le magma porterait la tombe, mais brûlerait le joueur venu la chercher.
            if (!state.is(Blocks.MAGMA_BLOCK) && state.isFaceSturdy(level, cursor, Direction.UP)) {
                return PlacementRules.Cell.SUPPORT;
            }
            return PlacementRules.Cell.OBSTACLE;
        }
    }
}
