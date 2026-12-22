package fr.matheo.soulgrave.gametest;

import java.util.List;
import java.util.Optional;

import fr.matheo.soulgrave.block.GraveBlockEntity;
import fr.matheo.soulgrave.death.data.DeathPoint;
import fr.matheo.soulgrave.death.data.DeathPointsData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Outils partagés des GameTests (aucun test ici). */
final class GameTestSupport {

    private GameTestSupport() {}

    /** Échoue le test (toute exception non rattrapée fait échouer un GameTest). */
    static void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException("GameTest Soulgrave : " + message);
        }
    }

    /** Joueur factice en SURVIE à une position relative à la structure. */
    static ServerPlayer survivalPlayer(GameTestHelper helper, double x, double y, double z) {
        Vec3 abs = helper.absoluteVec(new Vec3(x + 0.5, y, z + 0.5));
        return survivalPlayerAbs(helper, abs.x, abs.y, abs.z);
    }

    /** Joueur factice en SURVIE à une position absolue. */
    static ServerPlayer survivalPlayerAbs(GameTestHelper helper, double x, double y, double z) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(x, y, z);
        // Un ServerPlayer est invulnérable à TOUT (même à kill) tant que son client n'a pas annoncé la fin du chargement
        // (ServerPlayer#isInvulnerableTo -> connection.hasClientLoaded()). Le joueur factice n'a pas de client et le
        // délai de secours (60 ticks) dépasse la durée des tests : on lui fait recevoir le paquet du vrai client.
        new ServerboundPlayerLoadedPacket().handle(player.connection);
        check(player.connection.hasClientLoaded(), "le joueur factice doit être marqué « client chargé »");
        return player;
    }

    /** Plateforme de pierre carrée (demi-côté {@code half}) à la hauteur relative {@code y}. */
    static void platform(GameTestHelper helper, int half, int y) {
        ServerLevel level = helper.getLevel();
        for (int x = -half; x <= half; x++) {
            for (int z = -half; z <= half; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.STONE.defaultBlockState(), 3);
            }
        }
    }

    /** Équipe l'armure (casque + plastron en fer) et remplit le curseur d'un objet : 64 terres + une épée en diamant. */
    static void fill(ServerPlayer player) {
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
        player.getInventory().setItem(1, new ItemStack(Items.DIRT, 64));
    }

    /** Tue le joueur par la voie normale (déclenche le mixin de mort) et vérifie qu'il est réellement mort. */
    static void kill(ServerPlayer player) {
        player.kill((ServerLevel) player.level());
        check(player.isDeadOrDying(), "kill() n'a pas tué le joueur factice " + describe(player));
    }

    /** État du joueur utile pour comprendre un échec. */
    static String describe(ServerPlayer player) {
        int stacks = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (!player.getInventory().getItem(i).isEmpty()) {
                stacks++;
            }
        }
        int points = DeathPointsData.get(((ServerLevel) player.level()).getServer()).list(player.getUUID()).size();
        return "[mode=" + player.gameMode.getGameModeForPlayer()
                + ", isDeadOrDying=" + player.isDeadOrDying()
                + ", vie=" + player.getHealth()
                + ", clientChargé=" + player.connection.hasClientLoaded()
                + ", invulnérable=" + player.getAbilities().invulnerable
                + ", piles restantes=" + stacks
                + ", points de mort=" + points
                + ", position=" + player.blockPosition() + "]";
    }

    /** Dernière tombe non récupérée du joueur, d'après les points de mort enregistrés. */
    static GraveBlockEntity latestGrave(GameTestHelper helper, ServerPlayer owner) {
        Optional<DeathPoint> point = DeathPointsData.get(helper.getLevel().getServer()).latest(owner.getUUID());
        check(point.isPresent(), "aucun point de mort enregistré : la tombe n'a pas été créée " + describe(owner));
        ServerLevel level = helper.getLevel().getServer().getLevel(point.get().dimension());
        check(level != null, "dimension de la tombe introuvable");
        check(level.getBlockEntity(point.get().pos()) instanceof GraveBlockEntity, "pas de GraveBlockEntity en " + point.get().pos());
        return (GraveBlockEntity) level.getBlockEntity(point.get().pos());
    }

    /** Clic droit réel sur le bloc, par le chemin serveur (contrôle d'accès compris). */
    static void useBlock(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND, hit);
    }

    static boolean emptyInventory(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (!player.getInventory().getItem(i).isEmpty()) {
                return false;
            }
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!player.getItemBySlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    static int countItem(ServerPlayer player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    static int countItem(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** Nombre d'objets d'un type au sol dans 4 blocs autour du joueur. */
    static int groundCount(GameTestHelper helper, ServerPlayer around, Item item) {
        AABB box = around.getBoundingBox().inflate(4);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, box).stream()
                .filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }
}
