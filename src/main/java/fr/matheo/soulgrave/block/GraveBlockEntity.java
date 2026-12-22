package fr.matheo.soulgrave.block;

import java.util.List;
import java.util.UUID;

import fr.matheo.soulgrave.ModRegistries;
import fr.matheo.soulgrave.config.SoulgraveConfig;
import fr.matheo.soulgrave.death.GraveContents;
import fr.matheo.soulgrave.death.GraveRecovery;
import fr.matheo.soulgrave.death.GraveRules;
import fr.matheo.soulgrave.item.KeyAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Données d'une tombe.
 * <ul>
 *   <li>N'est volontairement PAS un {@code Container} : entonnoirs et mods de tuyaux ne peuvent rien en extraire.</li>
 *   <li>Rien n'est synchronisé au client (pas de {@code getUpdateTag}) : le contenu ne passe que par l'aperçu,
 *       après contrôle d'accès côté serveur.</li>
 *   <li>Aucun ticker : l'expiration passe par un tick programmé (voir {@link GraveBlock}).</li>
 * </ul>
 */
public class GraveBlockEntity extends BlockEntity {
    /** Version du format de sauvegarde, à incrémenter si les champs changent de sens. */
    public static final int DATA_VERSION = 1;
    /** Propriétaire d'une tombe posée sans mort (mode créatif, /setblock). */
    public static final UUID NO_OWNER = new UUID(0L, 0L);

    private UUID graveId = UUID.randomUUID();
    private UUID owner = NO_OWNER;
    private String ownerName = "";
    private GraveContents contents = GraveContents.EMPTY;
    private long deathGameTime;
    private ResourceKey<Level> dimension = Level.OVERWORLD;
    private int graveLevel = GraveLevelProperty.MIN;
    private long protectedUntilTick;
    private long expiresAtTick = GraveRules.NEVER;
    private boolean unguarded;

    /**
     * Verrou anti-duplication : passe à vrai dès que le contenu est pris, et ne revient jamais en arrière.
     * Non sauvegardé : {@link #claim()} vide aussi le contenu, qui, lui, est sauvegardé.
     */
    private boolean claimed;

    public GraveBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.GRAVE_BLOCK_ENTITY, pos, state);
    }

    /** Écrit toutes les données de la mort en une fois, puis marque le chunk à sauvegarder. */
    public void initialize(UUID graveId, UUID owner, String ownerName, GraveContents contents, long deathGameTime,
                           ResourceKey<Level> dimension, int graveLevel, long protectedUntilTick,
                           long expiresAtTick, boolean unguarded) {
        this.graveId = graveId;
        this.owner = owner;
        this.ownerName = ownerName;
        this.contents = contents;
        this.deathGameTime = deathGameTime;
        this.dimension = dimension;
        this.graveLevel = GraveLevelProperty.clamp(graveLevel);
        this.protectedUntilTick = protectedUntilTick;
        this.expiresAtTick = expiresAtTick;
        this.unguarded = unguarded;
        this.claimed = false;
        setChanged();
    }

    /**
     * Prend tout le contenu, une seule fois. Les appels suivants (double clic, deux joueurs au même tick,
     * casse pendant la récupération) reçoivent un contenu vide.
     */
    public GraveContents claim() {
        if (claimed) {
            return GraveContents.EMPTY;
        }
        claimed = true;
        GraveContents taken = contents;
        contents = GraveContents.EMPTY;
        setChanged();
        return taken;
    }

    // ------------------------------------------------------------------ Accès

    public boolean isProtectedAt(long gameTime) {
        return GraveRules.isProtected(protectedUntilTick, gameTime, SoulgraveConfig.get().protectionEnabled(), unguarded);
    }

    /** Propriétaire, tombe sans protection en cours, ou porteur d'une clé valide. À appeler côté serveur. */
    public boolean canOpen(Player p, long gameTime) {
        return owner.equals(p.getUUID())
                || !isProtectedAt(gameTime)
                || KeyAccess.hasValidKey(p, graveId, owner, getBlockPos(), gameTime);
    }

    public boolean isExpiredAt(long gameTime) {
        return GraveRules.isExpired(expiresAtTick, gameTime);
    }

    /** Vrai s'il n'y a plus rien à prendre. */
    public boolean isEmptied() {
        return claimed || contents.isEmpty();
    }

    /** Copie des objets, pour l'aperçu : la modifier ne change pas la tombe. */
    public List<ItemStack> viewItems() {
        return contents.copyStacks();
    }

    public UUID graveId() { return graveId; }

    public UUID owner() { return owner; }

    public String ownerName() { return ownerName; }

    public int xp() { return contents.xp(); }

    public long deathGameTime() { return deathGameTime; }

    public ResourceKey<Level> dimension() { return dimension; }

    /** Niveau de la tombe (1..5). Nommé ainsi car {@code getLevel()} désigne déjà le monde. */
    public int graveLevel() { return graveLevel; }

    public long protectedUntilTick() { return protectedUntilTick; }

    public long expiresAtTick() { return expiresAtTick; }

    public boolean unguarded() { return unguarded; }

    // ------------------------------------------------------------------ Filet de sécurité

    /**
     * Appelé quand le bloc disparaît, quelle qu'en soit la cause (casse d'un opérateur, commande, autre mod,
     * dragon). Si le contenu n'a pas été pris, il est déposé au sol plutôt que perdu. Après une récupération
     * normale la tombe est déjà vide : il ne se passe rien.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel serverLevel && !isEmptied()) {
            GraveRecovery.dropAll(serverLevel, pos, this);
        }
    }

    // ------------------------------------------------------------------ Sauvegarde

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("dataVersion", DATA_VERSION);
        output.store("graveId", UUIDUtil.CODEC, graveId);
        output.store("owner", UUIDUtil.CODEC, owner);
        output.putString("ownerName", ownerName);
        // Écrit entrée par entrée : à la lecture, un objet devenu illisible (mod retiré) n'emporte pas les autres.
        ValueOutput.TypedOutputList<GraveContents.Entry> items = output.list("items", GraveContents.Entry.CODEC);
        for (GraveContents.Entry entry : contents.entries()) {
            items.add(entry);
        }
        output.putInt("xp", contents.xp());
        output.putLong("deathGameTime", deathGameTime);
        output.store("dimension", Level.RESOURCE_KEY_CODEC, dimension);
        output.putInt("level", graveLevel);
        output.putLong("protectedUntilTick", protectedUntilTick);
        output.putLong("expiresAtTick", expiresAtTick);
        output.putBoolean("unguarded", unguarded);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        // Un seul format existe pour l'instant : les futures migrations se brancheront sur input.getIntOr("dataVersion", 1).
        graveId = input.read("graveId", UUIDUtil.CODEC).orElse(graveId);
        owner = input.read("owner", UUIDUtil.CODEC).orElse(NO_OWNER);
        ownerName = input.getStringOr("ownerName", "");
        List<GraveContents.Entry> entries = input.listOrEmpty("items", GraveContents.Entry.CODEC).stream()
                .filter(entry -> !entry.stack().isEmpty())
                .toList();
        contents = new GraveContents(entries, input.getIntOr("xp", 0));
        deathGameTime = input.getLongOr("deathGameTime", 0L);
        dimension = input.read("dimension", Level.RESOURCE_KEY_CODEC).orElse(Level.OVERWORLD);
        graveLevel = GraveLevelProperty.clamp(input.getIntOr("level", GraveLevelProperty.MIN));
        protectedUntilTick = input.getLongOr("protectedUntilTick", 0L);
        expiresAtTick = input.getLongOr("expiresAtTick", GraveRules.NEVER);
        unguarded = input.getBooleanOr("unguarded", false);
    }
}
