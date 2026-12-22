package fr.matheo.soulgrave.compat;

import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

/** Enregistrement des blocs, des objets et des onglets créatifs. */
public final class Registrar {

    private Registrar() {}

    /** Crée et enregistre un bloc ; depuis 1.21.2 l'id doit figurer dans les Properties avant la construction. */
    public static Block block(String path, Function<BlockBehaviour.Properties, ? extends Block> factory,
                              BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = Ids.key(Registries.BLOCK, path);
        //? if >=1.21.2 {
        properties = properties.setId(key);
        //?}
        Block block = factory.apply(properties);
        return Registry.register(BuiltInRegistries.BLOCK, key, block);
    }

    /** Crée et enregistre un objet ; même règle que pour les blocs. */
    public static Item item(String path, Function<Item.Properties, ? extends Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = Ids.key(Registries.ITEM, path);
        //? if >=1.21.2 {
        properties = properties.setId(key);
        //?}
        Item item = factory.apply(properties);
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    /** Objet d'un bloc, nommé d'après la clé de traduction du bloc. */
    public static Item blockItem(String path, Block block) {
        Item.Properties properties = new Item.Properties();
        //? if >=1.21.2 {
        properties = properties.useBlockDescriptionPrefix();
        //?}
        // Avant 1.21.2, BlockItem reprend de lui-même le nom du bloc.
        return item(path, p -> new BlockItem(block, p), properties);
    }

    /** Bloc que les pistons ne déplacent ni ne cassent. */
    public static BlockBehaviour.Properties immovable(BlockBehaviour.Properties properties) {
        //? if >=26.3 {
        /*return properties.pushReaction(PushReaction.IMMOVEABLE);
        *///?} else {
        return properties.pushReaction(PushReaction.BLOCK);
        //?}
    }

    /** Ajoute des objets à la fin d'un onglet créatif vanilla. */
    public static void addToTab(ResourceKey<CreativeModeTab> tab, Item... items) {
        //? if >=26.1 {
        net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(tab).register(entries -> {
            for (Item item : items) {
                entries.accept(item);
            }
        });
        //?} else {
        /*net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.modifyEntriesEvent(tab).register(entries -> {
            for (Item item : items) {
                entries.accept(item);
            }
        });
        *///?}
    }
}
