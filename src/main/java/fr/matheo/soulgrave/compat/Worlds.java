package fr.matheo.soulgrave.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;

/** Monde : hauteurs, règles de jeu, spawn, tables de butin. */
public final class Worlds {

    private Worlds() {}

    /** Hauteur du bloc le plus bas. */
    public static int minY(Level level) {
        //? if >=1.21.2 {
        return level.getMinY();
        //?} else {
        /*return level.getMinBuildHeight();
        *///?}
    }

    /** Hauteur du bloc le plus haut (incluse ; l'ancienne méthode renvoyait la hauteur suivante). */
    public static int maxY(Level level) {
        //? if >=1.21.2 {
        return level.getMaxY();
        //?} else {
        /*return level.getMaxBuildHeight() - 1;
        *///?}
    }

    /** Règle de jeu keepInventory. */
    public static boolean keepInventory(ServerLevel level) {
        //? if >=1.21.11 {
        return level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY);
        //?} else {
        /*return level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY);
        *///?}
    }

    /** Point d'apparition du monde. */
    public static BlockPos spawnPoint(ServerLevel level) {
        //? if >=1.21.9 {
        return level.getRespawnData().pos();
        //?} else {
        /*return level.getSharedSpawnPos();
        *///?}
    }

    /** Ajoute à une table de butin un tirage d'une autre table. */
    public static void addNestedLoot(LootTable.Builder table, ResourceKey<LootTable> nested, HolderLookup.Provider registries) {
        //? if >=26.3 {
        /*table.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(registries.getOrThrow(nested))));
        *///?} else {
        table.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(nested)));
        //?}
    }
}
