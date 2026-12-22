package fr.matheo.soulgrave.block;

//? if <26.3 {
import com.mojang.serialization.MapCodec;
//?}

import fr.matheo.soulgrave.compat.Ids;
import fr.matheo.soulgrave.compat.Players;
import fr.matheo.soulgrave.compat.StoredBlock;
import fr.matheo.soulgrave.config.GraveLevels;
import fr.matheo.soulgrave.death.GraveRecovery;
import fr.matheo.soulgrave.death.GraveRules;
import fr.matheo.soulgrave.item.KeyAccess;
import fr.matheo.soulgrave.item.KeyBinding;
import fr.matheo.soulgrave.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
//? if <26.3 {
import net.minecraft.world.level.block.BaseEntityBlock;
//?}
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Bloc de tombe. Incassable à la main, insensible aux explosions et aux pistons (propriétés définies dans
 * {@code ModRegistries}). Clic droit : récupérer. Accroupi + clic droit : aperçu ({@link GraveInteractions}).
 */
public class GraveBlock extends StoredBlock {
    // Les codecs de blocs ont été supprimés en 26.3.
    //? if <26.3 {
    public static final MapCodec<GraveBlock> CODEC = simpleCodec(GraveBlock::new);
    //?}

    public GraveBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(GraveLevelProperty.LEVEL, GraveLevelProperty.MIN));
    }

    //? if <26.3 {
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }
    //?}

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GraveLevelProperty.LEVEL);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GraveBlockEntity(pos, state);
    }

    // ------------------------------------------------------------------ Interaction

    /** Une clé vierge tenue par le propriétaire se grave au lieu d'ouvrir : on laisse agir l'objet. */
    @Override
    protected boolean letItemAct(ItemStack stack, Level level, BlockPos pos, Player player) {
        KeyBinding binding = stack.get(KeyBinding.TYPE);
        // Clé non encore gravée (vierge OU déjà liée au joueur par un clic dans le vide) : l'objet la grave.
        return binding != null && binding.graveId().isEmpty()
                && level.getBlockEntity(pos) instanceof GraveBlockEntity grave
                && !level.isClientSide() && grave.owner().equals(player.getUUID());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // Le client ne connaît ni le propriétaire ni le contenu : il joue l'animation, le serveur décide.
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof GraveBlockEntity grave) {
            open(serverPlayer, serverLevel, pos, grave);
        }
        return InteractionResult.SUCCESS;
    }

    /** Tente de récupérer la tombe, après tous les contrôles d'accès. */
    private static void open(ServerPlayer player, ServerLevel level, BlockPos pos, GraveBlockEntity grave) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        if (grave.isEmptied()) {
            // Tombe décorative ou reste d'une récupération interrompue.
            Players.overlay(player, Component.translatable("message.soulgrave.grave_empty"));
            GraveRecovery.remove(level, pos, grave);
            return;
        }
        long now = level.getGameTime();
        if (grave.isExpiredAt(now)) {
            GraveRecovery.expire(level, pos, grave);
            return;
        }
        if (grave.canOpen(player, now)) {
            GraveRecovery.recover(player, grave);
            return;
        }
        // Le refus est affiché d'abord : la clé spéciale peut le remplacer par un message plus précis (recharge...).
        denyMessage(player, grave, now);
        if (KeyAccess.tryUseMasterKey(player, grave, now)) {
            GraveRecovery.recover(player, grave);
        }
    }

    /** Aperçu du contenu, soumis au même contrôle d'accès que la récupération (hors clé spéciale). */
    static void preview(ServerPlayer player, ServerLevel level, GraveBlockEntity grave) {
        long now = level.getGameTime();
        if (!player.isAlive()) {
            return;
        }
        if (grave.isEmptied()) {
            Players.overlay(player, Component.translatable("message.soulgrave.grave_empty"));
        } else if (grave.canOpen(player, now)) {
            ModNetwork.sendPreview(player, grave);
        } else {
            denyMessage(player, grave, now);
        }
    }

    private static void denyMessage(ServerPlayer player, GraveBlockEntity grave, long now) {
        Players.overlay(player, Component.translatable("message.soulgrave.grave_protected",
                GraveRules.minutesLeft(grave.protectedUntilTick(), now)));
    }

    // ------------------------------------------------------------------ Expiration

    /** Programme le tick d'expiration ; sans effet si la tombe n'expire jamais. */
    public static void scheduleExpiration(ServerLevel level, BlockPos pos, GraveBlockEntity grave) {
        if (grave.expiresAtTick() < 0) {
            return;
        }
        long delay = Math.max(1L, grave.expiresAtTick() - level.getGameTime());
        level.scheduleTick(pos, grave.getBlockState().getBlock(), (int) Math.min(Integer.MAX_VALUE, delay));
    }

    /**
     * Tick programmé. Minecraft le sauvegarde avec le chunk : une tombe déchargée expire à son prochain chargement.
     * S'il arrive trop tôt (autre mod, commande), on le reprogramme.
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof GraveBlockEntity grave)) {
            return;
        }
        if (grave.isExpiredAt(level.getGameTime())) {
            GraveRecovery.expire(level, pos, grave);
        } else {
            scheduleExpiration(level, pos, grave);
        }
    }

    // ------------------------------------------------------------------ Particules (client uniquement)

    /** Quelques particules, un peu plus nombreuses avec le niveau. Appelé par le client pour les blocs proches. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int graveLevel = state.getValue(GraveLevelProperty.LEVEL);
        if (random.nextInt(12 - graveLevel * 2) != 0) {
            return;
        }
        level.addParticle(particleFor(graveLevel),
                pos.getX() + random.nextDouble(), pos.getY() + 1.05, pos.getZ() + random.nextDouble(),
                0.0, 0.02, 0.0);
    }

    /** Particule définie dans la table de niveaux ; particule vanilla si l'identifiant est inconnu ou paramétré. */
    private static ParticleOptions particleFor(int graveLevel) {
        if (Ids.particleType(GraveLevels.stats(graveLevel).particle()) instanceof SimpleParticleType simple) {
            return simple;
        }
        return ParticleTypes.SOUL;
    }
}
