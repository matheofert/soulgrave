package fr.matheo.soulgrave.gametest;

import java.util.Optional;
import java.util.UUID;

import fr.matheo.soulgrave.ModRegistries;
import fr.matheo.soulgrave.block.GraveBlockEntity;
import fr.matheo.soulgrave.death.GraveContents;
import fr.matheo.soulgrave.death.GraveRecovery;
import fr.matheo.soulgrave.death.data.DeathPoint;
import fr.matheo.soulgrave.death.data.DeathPointsData;
import fr.matheo.soulgrave.block.GraveBlock;
import fr.matheo.soulgrave.item.ItemRegistrar;
import fr.matheo.soulgrave.item.KeyAccess;
import fr.matheo.soulgrave.item.KeyBinding;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;

/**
 * GameTests de Soulgrave. Structure : le modèle vide de Fabric ; chaque test construit lui-même son sol (pierre) autour
 * de sa position. Tout ce qui modifie un état global (règle keepInventory) se fait dans UN SEUL tick puis est restauré,
 * pour ne pas perturber les tests voisins qui tournent dans le même lot.
 * <p>
 * Les échecs passent par des exceptions ({@link GameTestSupport#check}) : le lanceur de GameTest échoue le test sur
 * toute exception non rattrapée.
 */
public class SoulgraveGameTests {

    private static final int MAX_TICKS = 40;

    // ------------------------------------------------------------------ Mort -> tombe

    @GameTest(maxTicks = MAX_TICKS)
    public void mortCreeUneTombeEtVideLInventaire(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.survivalPlayer(helper, 0, 2, 0);
        GameTestSupport.platform(helper, 6, 1);
        GameTestSupport.fill(player);

        GameTestSupport.kill(player);

        GraveBlockEntity grave = GameTestSupport.latestGrave(helper, player.getUUID());
        GameTestSupport.check(GameTestSupport.emptyInventory(player), "l'inventaire du joueur mort doit être vidé");
        GameTestSupport.check(GameTestSupport.countItem(grave.viewItems(), Items.DIRT) == 64, "la tombe doit contenir les 64 terres");
        GameTestSupport.check(grave.owner().equals(player.getUUID()), "propriétaire de la tombe");
        GameTestSupport.check(helper.getLevel().getBlockState(grave.getBlockPos()).getBlock() == ModRegistries.GRAVE_BLOCK, "bloc de tombe posé");
        helper.succeed();
    }

    @GameTest(maxTicks = MAX_TICKS)
    public void recuperationParLeProprietaire(GameTestHelper helper) {
        ServerPlayer dead = GameTestSupport.survivalPlayer(helper, 0, 2, 0);
        GameTestSupport.platform(helper, 6, 1);
        GameTestSupport.fill(dead);
        GameTestSupport.kill(dead);
        GraveBlockEntity grave = GameTestSupport.latestGrave(helper, dead.getUUID());

        // Le « nouveau corps » du propriétaire : même UUID, inventaire principal saturé => surplus au sol.
        ServerPlayer reborn = GameTestSupport.survivalPlayer(helper, 2, 2, 2);
        reborn.setUUID(dead.getUUID());
        for (int slot = 0; slot < 36; slot++) {
            reborn.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        GameTestSupport.check(grave.canOpen(reborn, helper.getLevel().getGameTime()), "le propriétaire doit pouvoir ouvrir");
        GameTestSupport.check(GraveRecovery.recover(reborn, grave), "recover doit réussir");

        GameTestSupport.check(reborn.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "casque rééquipé");
        GameTestSupport.check(reborn.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "plastron rééquipé");
        int onGround = GameTestSupport.groundCount(helper, reborn, Items.DIAMOND_SWORD)
                + GameTestSupport.groundCount(helper, reborn, Items.DIRT);
        GameTestSupport.check(onGround >= 1, "le surplus (inventaire plein) doit tomber au sol, trouvé : " + onGround);
        GameTestSupport.check(helper.getLevel().getBlockState(grave.getBlockPos()).getBlock() != ModRegistries.GRAVE_BLOCK, "la tombe doit disparaître");
        helper.succeed();
    }

    @GameTest(maxTicks = MAX_TICKS)
    public void refusAUnAutreJoueurPendantLaProtection(GameTestHelper helper) {
        ServerPlayer dead = GameTestSupport.survivalPlayer(helper, 0, 2, 0);
        GameTestSupport.platform(helper, 6, 1);
        GameTestSupport.fill(dead);
        GameTestSupport.kill(dead);
        GraveBlockEntity grave = GameTestSupport.latestGrave(helper, dead.getUUID());
        long now = helper.getLevel().getGameTime();
        GameTestSupport.check(grave.isProtectedAt(now), "la tombe doit être protégée juste après la mort (config par défaut : 30 min)");

        ServerPlayer thief = GameTestSupport.survivalPlayer(helper, 2, 2, 2);
        GameTestSupport.check(!grave.canOpen(thief, now), "un autre joueur ne doit pas pouvoir ouvrir");
        GameTestSupport.useBlock(helper, thief, grave.getBlockPos());
        GameTestSupport.check(!grave.isEmptied(), "le clic droit du pilleur ne doit rien prendre");
        GameTestSupport.check(GameTestSupport.emptyInventory(thief), "le pilleur ne doit rien avoir reçu");
        helper.succeed();
    }

    @GameTest(maxTicks = MAX_TICKS)
    public void cleDeTombeOuvrePendantLaProtection(GameTestHelper helper) {
        ServerPlayer dead = GameTestSupport.survivalPlayer(helper, 0, 2, 0);
        GameTestSupport.platform(helper, 6, 1);
        GameTestSupport.fill(dead);
        GameTestSupport.kill(dead);
        GraveBlockEntity grave = GameTestSupport.latestGrave(helper, dead.getUUID());
        ServerLevel level = helper.getLevel();

        ServerPlayer friend = GameTestSupport.survivalPlayer(helper, 2, 2, 2);
        ItemStack key = new ItemStack(ItemRegistrar.GRAVE_KEY);
        key.set(KeyBinding.TYPE, KeyBinding.forGrave(grave.owner(), grave.graveId(), GlobalPos.of(level.dimension(), grave.getBlockPos())));
        friend.setItemInHand(InteractionHand.MAIN_HAND, key);

        GameTestSupport.check(grave.isProtectedAt(level.getGameTime()), "précondition : tombe protégée");
        GameTestSupport.check(grave.canOpen(friend, level.getGameTime()), "la clé liée à la tombe doit ouvrir");
        GameTestSupport.useBlock(helper, friend, grave.getBlockPos());
        GameTestSupport.check(grave.isEmptied(), "la tombe doit avoir été vidée par le porteur de la clé");
        GameTestSupport.check(GameTestSupport.countItem(friend, Items.DIRT) == 64, "le porteur de la clé reçoit le contenu");

        // Une clé liée à une AUTRE tombe ne doit rien ouvrir.
        ServerPlayer wrong = GameTestSupport.survivalPlayer(helper, -2, 2, -2);
        ItemStack wrongKey = new ItemStack(ItemRegistrar.GRAVE_KEY);
        wrongKey.set(KeyBinding.TYPE, KeyBinding.forGrave(UUID.randomUUID(), UUID.randomUUID(), GlobalPos.of(level.dimension(), BlockPos.ZERO)));
        wrong.setItemInHand(InteractionHand.MAIN_HAND, wrongKey);
        GameTestSupport.check(!KeyAccess.hasValidKey(wrong, grave.graveId(), grave.owner(), grave.getBlockPos(), level.getGameTime()),
                "une clé liée à une autre tombe ne doit rien ouvrir");
        helper.succeed();
    }

    @GameTest(maxTicks = MAX_TICKS)
    public void doubleRecuperationSansDuplication(GameTestHelper helper) {
        ServerPlayer dead = GameTestSupport.survivalPlayer(helper, 0, 2, 0);
        GameTestSupport.platform(helper, 6, 1);
        GameTestSupport.fill(dead);
        GameTestSupport.kill(dead);
        GraveBlockEntity grave = GameTestSupport.latestGrave(helper, dead.getUUID());

        ServerPlayer reborn = GameTestSupport.survivalPlayer(helper, 2, 2, 2);
        reborn.setUUID(dead.getUUID());
        GameTestSupport.check(GraveRecovery.recover(reborn, grave), "première récupération");
        int first = GameTestSupport.countItem(reborn, Items.DIRT);
        GameTestSupport.check(first == 64, "64 terres après la première récupération, trouvé " + first);

        GameTestSupport.check(!GraveRecovery.recover(reborn, grave), "la seconde récupération doit être refusée");
        GameTestSupport.check(GameTestSupport.countItem(reborn, Items.DIRT) == 64, "aucune duplication");
        GameTestSupport.check(GameTestSupport.groundCount(helper, reborn, Items.DIRT) == 0, "rien de plus au sol");
        helper.succeed();
    }

    // ------------------------------------------------------------------ Positions sûres

    @GameTest(maxTicks = MAX_TICKS)
    public void mortDansLeVideTombeAPositionSure(GameTestHelper helper) {
        GameTestSupport.platform(helper, 6, 1);
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(0, 1, 0));
        // Le joueur est loin sous le monde : la tombe doit être rapportée sur le sol de la plateforme.
        ServerPlayer player = GameTestSupport.survivalPlayerAbs(helper, floor.getX() + 0.5, level.getMinY() - 20, floor.getZ() + 0.5);
        GameTestSupport.fill(player);
        GameTestSupport.kill(player);

        GraveBlockEntity grave = GameTestSupport.latestGrave(helper, player.getUUID());
        BlockPos pos = grave.getBlockPos();
        GameTestSupport.check(pos.getY() > level.getMinY(), "la tombe doit être au-dessus du fond du monde : " + pos);
        GameTestSupport.check(level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP),
                "la tombe doit reposer sur un bloc plein : " + pos);
        GameTestSupport.check(GameTestSupport.emptyInventory(player), "inventaire vidé seulement après placement réussi");
        helper.succeed();
    }

    @GameTest(maxTicks = MAX_TICKS)
    public void mortDansLaLaveTombeAPositionSure(GameTestHelper helper) {
        GameTestSupport.platform(helper, 6, 1);
        ServerLevel level = helper.getLevel();
        // Pierre en dessous, lave 3x3 au centre à la hauteur du sol.
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.LAVA.defaultBlockState(), 3);
            }
        }
        ServerPlayer player = GameTestSupport.survivalPlayer(helper, 0, 1, 0);
        GameTestSupport.fill(player);
        GameTestSupport.kill(player);

        GraveBlockEntity grave = GameTestSupport.latestGrave(helper, player.getUUID());
        BlockPos pos = grave.getBlockPos();
        GameTestSupport.check(!level.getFluidState(pos).is(net.minecraft.tags.FluidTags.LAVA), "la tombe ne doit pas être dans la lave : " + pos);
        GameTestSupport.check(!level.getBlockState(pos.below()).is(Blocks.LAVA), "la tombe ne doit pas être posée sur la lave : " + pos);
        GameTestSupport.check(!level.getBlockState(pos.below()).isAir(), "la tombe doit reposer sur un bloc : " + pos);
        helper.succeed();
    }

    // ------------------------------------------------------------------ keepInventory / expiration

    @GameTest(maxTicks = MAX_TICKS)
    public void keepInventoryPasDeTombe(GameTestHelper helper) {
        GameTestSupport.platform(helper, 6, 1);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = GameTestSupport.survivalPlayer(helper, 0, 2, 0);
        GameTestSupport.fill(player);

        boolean previous = level.getGameRules().get(GameRules.KEEP_INVENTORY);
        try {
            // Tout se passe dans CE tick : la règle est restaurée avant que les tests voisins ne reprennent la main.
            level.getGameRules().set(GameRules.KEEP_INVENTORY, true, level.getServer());
            GameTestSupport.kill(player);
        } finally {
            level.getGameRules().set(GameRules.KEEP_INVENTORY, previous, level.getServer());
        }

        Optional<DeathPoint> point = DeathPointsData.get(level.getServer()).latest(player.getUUID());
        GameTestSupport.check(point.isEmpty(), "keepInventory : aucun point de mort ne doit être enregistré");
        GameTestSupport.check(GameTestSupport.countItem(player, Items.DIRT) == 64, "keepInventory : l'inventaire reste au joueur");
        helper.succeed();
    }

    @GameTest(maxTicks = MAX_TICKS)
    public void expirationDeposeLesObjetsAuSol(GameTestHelper helper) {
        ServerPlayer dead = GameTestSupport.survivalPlayer(helper, 0, 2, 0);
        GameTestSupport.platform(helper, 6, 1);
        GameTestSupport.fill(dead);
        GameTestSupport.kill(dead);
        GraveBlockEntity grave = GameTestSupport.latestGrave(helper, dead.getUUID());
        ServerLevel level = helper.getLevel();
        BlockPos pos = grave.getBlockPos();

        // On ramène l'expiration à « maintenant + 1 tick » (la config ne peut pas être modifiée sans toucher aux voisins),
        // puis on programme le tick exactement comme le fait le mod à la mort.
        long now = level.getGameTime();
        GraveContents same = new GraveContents(grave.viewItems().stream()
                .map(stack -> new GraveContents.Entry(GraveContents.NO_SLOT, stack.copy())).toList(), grave.xp());
        grave.initialize(grave.graveId(), grave.owner(), grave.ownerName(), same, grave.deathGameTime(),
                grave.dimension(), grave.graveLevel(), now, now + 1, false);
        GraveBlock.scheduleExpiration(level, pos, grave);

        helper.runAfterDelay(5, () -> {
            GameTestSupport.check(level.getBlockState(pos).getBlock() != ModRegistries.GRAVE_BLOCK, "la tombe expirée doit disparaître");
            AABB around = new AABB(pos).inflate(3);
            int dirt = level.getEntitiesOfClass(ItemEntity.class, around).stream()
                    .filter(e -> e.getItem().is(Items.DIRT)).mapToInt(e -> e.getItem().getCount()).sum();
            GameTestSupport.check(dirt == 64, "les 64 terres doivent être au sol, trouvé " + dirt);
            helper.succeed();
        });
    }
}
