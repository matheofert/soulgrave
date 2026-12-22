package fr.matheo.soulgrave.item;

import java.util.Optional;

import fr.matheo.soulgrave.compat.ModItem;
import fr.matheo.soulgrave.compat.Players;
import fr.matheo.soulgrave.compat.Worlds;
import fr.matheo.soulgrave.death.data.DeathPoint;
import fr.matheo.soulgrave.death.data.DeathPointsData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tablette de rappel : téléporte le joueur près de sa dernière tombe non récupérée.
 * <ul>
 *   <li>Cooldown par joueur (config {@code recallCooldownSeconds}), en mémoire.</li>
 *   <li>Coût en NIVEAUX d'XP (config {@code recallXpLevelCost}) + la tablette est consommée (sauf créatif).</li>
 *   <li>Sécurité (config {@code recallSafetyCheck}) : la zone d'arrivée ne doit contenir ni lave, ni feu, ni vide ;
 *       un point sûr voisin est cherché dans le rayon {@code searchRadiusBase}.</li>
 *   <li>ÉCHEC ⇒ RIEN n'est consommé : ni XP, ni tablette, ni cooldown. Tout est vérifié AVANT la téléportation,
 *       les coûts ne sont appliqués qu'après.</li>
 * </ul>
 */
public class RecallTabletItem extends ModItem {

    /** Cooldowns en mémoire, un par joueur (pure logique, voir {@link PlayerCooldowns}). */
    private static final PlayerCooldowns COOLDOWNS = new PlayerCooldowns();

    /** Rayon de recherche borné pour éviter un balayage coûteux si la config est extrême. */
    private static final int MAX_RADIUS = 16;
    /** Écart vertical exploré autour de la tombe. */
    private static final int VERTICAL = 4;

    public RecallTabletItem(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult onUse(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp) {
            recall(sp, player.getItemInHand(hand));
        }
        return InteractionResult.SUCCESS;
    }

    /** Déroulé complet : vérifications → téléportation → application des coûts. */
    private static void recall(ServerPlayer player, ItemStack tablet) {
        MinecraftServer server = player.level().getServer();
        long now = player.level().getGameTime();
        boolean creative = player.getAbilities().instabuild;

        // 1) Cooldown
        long cdTicks = Math.max(0, ItemConfig.recallCooldownSeconds()) * 20L;
        long remaining = COOLDOWNS.remainingTicks(player.getUUID(), now, cdTicks);
        if (remaining > 0L) {
            Players.overlay(player, Component.translatable("message.soulgrave.recall.cooldown",
                    (remaining + 19L) / 20L));
            return;
        }

        // 2) Coût en niveaux d'XP (vérifié, pas encore retiré)
        int cost = creative ? 0 : Math.max(0, ItemConfig.recallXpLevelCost());
        if (player.experienceLevel < cost) {
            Players.overlay(player, Component.translatable("message.soulgrave.recall.no_xp", cost));
            return;
        }

        // 3) Destination : dernière tombe non récupérée
        Optional<DeathPoint> latest = DeathPointsData.get(server).latest(player.getUUID());
        if (latest.isEmpty()) {
            Players.overlay(player, Component.translatable("message.soulgrave.recall.no_grave"));
            return;
        }
        DeathPoint dp = latest.get();
        ServerLevel target = server.getLevel(dp.dimension());
        if (target == null) { // dimension supprimée / non chargée
            Players.overlay(player, Component.translatable("message.soulgrave.recall.no_dimension"));
            return;
        }

        // 4) Point d'arrivée sûr
        Optional<BlockPos> feet = chooseArrival(target, dp.pos());
        if (feet.isEmpty()) {
            Players.overlay(player, Component.translatable("message.soulgrave.recall.unsafe"));
            return;
        }

        // 5) Téléportation (rien de consommé jusqu'ici)
        BlockPos p = feet.get();
        Players.teleport(player, target, p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
        // Garde-fou : si la téléportation n'a pas eu lieu (annulée par un autre mod), on ne facture rien.
        if (player.level() != target) {
            Players.overlay(player, Component.translatable("message.soulgrave.recall.failed"));
            return;
        }

        // 6) Application des coûts, uniquement après succès
        if (cost > 0) {
            player.giveExperienceLevels(-cost);
        }
        if (!creative) {
            tablet.shrink(1);
        }
        COOLDOWNS.record(player.getUUID(), now);
        Players.overlay(player, Component.translatable("message.soulgrave.recall.done"));
    }

    /** Choisit les pieds d'arrivée : au-dessus de la tombe si la vérification est désactivée, sinon recherche sûre. */
    private static Optional<BlockPos> chooseArrival(ServerLevel level, BlockPos grave) {
        if (!ItemConfig.recallSafetyCheck()) {
            return Optional.of(grave.above());
        }
        int radius = Math.max(1, Math.min(MAX_RADIUS, ItemConfig.searchRadiusBase()));
        return RecallSafety.findSafe(grave, radius, VERTICAL, Worlds.minY(level) + 1, Worlds.maxY(level) - 2,
                feet -> isSafeFeet(level, feet, grave));
    }

    /** Un joueur peut-il se tenir ici (pieds en {@code feet}) sans danger ? */
    private static boolean isSafeFeet(ServerLevel level, BlockPos feet, BlockPos grave) {
        if (feet.equals(grave) || !level.getWorldBorder().isWithinBounds(feet)) {
            return false;
        }
        BlockPos head = feet.above();
        BlockPos below = feet.below();
        // Corps libre : ni collision, ni fluide, ni bloc dangereux
        if (!isFreeAndHarmless(level, feet) || !isFreeAndHarmless(level, head)) {
            return false;
        }
        // Sol solide (donc pas de vide) et non dangereux
        BlockState floor = level.getBlockState(below);
        if (!floor.isFaceSturdy(level, below, Direction.UP) || isHazard(floor)
                || floor.getFluidState().is(FluidTags.LAVA)) {
            return false;
        }
        // Pas de lave / feu / cactus collé aux pieds (4 côtés) ni juste en dessous
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState side = level.getBlockState(feet.relative(d));
            if (isHazard(side) || side.getFluidState().is(FluidTags.LAVA)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isFreeAndHarmless(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty()
                && state.getFluidState().isEmpty()
                && !isHazard(state);
    }

    /** Blocs qui blessent ou piègent (feu, magma, cactus, baies, rose du wither, neige poudreuse, toile). */
    private static boolean isHazard(BlockState state) {
        return state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES)
                || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS)
                || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE)
                || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.COBWEB);
    }
}
