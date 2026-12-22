package fr.matheo.soulgrave;

import java.util.Set;

import fr.matheo.soulgrave.block.GraveBlock;
import fr.matheo.soulgrave.block.GraveBlockEntity;
import fr.matheo.soulgrave.block.GraveLevelProperty;
import fr.matheo.soulgrave.config.SoulgraveConfig;
import fr.matheo.soulgrave.item.ItemRegistrar;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;

/** Registres du mod : bloc, BlockEntity, particule, objets (délégués au lot C) et butin injecté. */
public final class ModRegistries {
    /** Dureté des blocs indestructibles vanilla (bedrock). */
    private static final float UNBREAKABLE = -1.0F;
    /** Résistance aux explosions de la bedrock. */
    private static final float BLAST_PROOF = 3_600_000.0F;

    public static final Block GRAVE_BLOCK = registerGraveBlock();

    /** Objet du bloc : ni craftable ni présent dans un onglet créatif, utile aux icônes et aux commandes. */
    public static final Item GRAVE_ITEM = registerGraveItem();

    public static final BlockEntityType<GraveBlockEntity> GRAVE_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, Soulgrave.id("grave"),
            FabricBlockEntityTypeBuilder.<GraveBlockEntity>create(GraveBlockEntity::new, GRAVE_BLOCK).build());

    public static final SimpleParticleType GRAVE_AMBIENT = Registry.register(
            BuiltInRegistries.PARTICLE_TYPE, Soulgrave.id("grave_ambient"), FabricParticleTypes.simple());

    // Butin (tables fournies par le lot D)
    private static final ResourceKey<LootTable> MASTER_KEY_LOOT = lootTable("inject/master_key_rare");
    private static final ResourceKey<LootTable> SOUL_FRAGMENT_LOOT = lootTable("inject/soul_fragments");
    private static final Set<Identifier> MASTER_KEY_CHESTS = Set.of(
            chest("simple_dungeon"), chest("bastion_treasure"), chest("ancient_city"));
    private static final Set<Identifier> SOUL_FRAGMENT_CHESTS = Set.of(
            chest("simple_dungeon"), chest("bastion_other"), chest("ancient_city"));

    private ModRegistries() {}

    /** À appeler une fois dans {@code onInitialize} : charger cette classe suffit à remplir ses registres. */
    public static void register() {
        ItemRegistrar.register();
        registerLootInjection();
    }

    private static Block registerGraveBlock() {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Soulgrave.id("grave"));
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .setId(key)
                .mapColor(MapColor.STONE)
                .sound(SoundType.STONE)
                .strength(UNBREAKABLE, BLAST_PROOF)
                .pushReaction(PushReaction.BLOCK)
                // La tombe ne se lâche pas elle-même ; son contenu est géré par GraveRecovery.
                .noLootTable()
                // Les futurs modèles 3D ne rempliront pas tout le cube.
                .noOcclusion()
                .lightLevel(state -> 2 + state.getValue(GraveLevelProperty.LEVEL));
        return Registry.register(BuiltInRegistries.BLOCK, key, new GraveBlock(properties));
    }

    private static Item registerGraveItem() {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Soulgrave.id("grave"));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new BlockItem(GRAVE_BLOCK, new Item.Properties().useBlockDescriptionPrefix().setId(key)));
    }

    /**
     * Ajoute nos tables de butin aux coffres vanilla. Uniquement aux tables d'origine : si un datapack remplace
     * un coffre, son auteur garde le dernier mot. La clé spéciale suit l'option {@code masterKeyEnabled}
     * (lue au chargement des données : un {@code /reload} applique un changement).
     */
    private static void registerLootInjection() {
        LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
            if (!source.isBuiltin()) {
                return;
            }
            Identifier id = key.identifier();
            if (MASTER_KEY_CHESTS.contains(id) && SoulgraveConfig.get().masterKeyEnabled()) {
                tableBuilder.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(MASTER_KEY_LOOT)));
            }
            if (SOUL_FRAGMENT_CHESTS.contains(id)) {
                tableBuilder.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(SOUL_FRAGMENT_LOOT)));
            }
        });
    }

    private static ResourceKey<LootTable> lootTable(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, Soulgrave.id(path));
    }

    private static Identifier chest(String name) {
        return Identifier.withDefaultNamespace("chests/" + name);
    }
}
