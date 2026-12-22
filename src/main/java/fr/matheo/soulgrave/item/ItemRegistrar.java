package fr.matheo.soulgrave.item;

import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.LodestoneTracker;

import java.util.Optional;

/**
 * Enregistrement des objets du lot C. {@code ModRegistries} (lot A) n'a qu'à appeler
 * {@link #register()} UNE fois, dans {@code onInitialize}, après la config.
 * <p>
 * Enregistre : le composant {@code soulgrave:key_binding}, puis {@code grave_key}, {@code master_key},
 * {@code death_compass}, {@code recall_tablet}, {@code soul_fragment}, et les place dans les onglets créatifs.
 * Le BlockItem de la tombe reste au lot A (il dépend du bloc).
 */
public final class ItemRegistrar {

    /** Identifiant de mod (dupliqué ici pour ne dépendre d'aucun autre lot). */
    public static final String MOD_ID = "soulgrave";

    public static Item GRAVE_KEY;
    public static Item MASTER_KEY;
    public static Item DEATH_COMPASS;
    public static Item RECALL_TABLET;
    public static Item SOUL_FRAGMENT;

    private static boolean registered = false;

    private ItemRegistrar() {}

    /** Idempotent : un second appel est ignoré (évite le crash « doublon de registre »). */
    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;

        KeyBinding.register();

        GRAVE_KEY = item("grave_key", GraveKeyItem::new,
                new Item.Properties().stacksTo(1).component(KeyBinding.TYPE, KeyBinding.EMPTY));
        MASTER_KEY = item("master_key", MasterKeyItem::new,
                new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
        DEATH_COMPASS = item("death_compass", DeathCompassItem::new,
                new Item.Properties().stacksTo(1)
                        .component(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.empty(), false)));
        RECALL_TABLET = item("recall_tablet", RecallTabletItem::new,
                new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
        SOUL_FRAGMENT = item("soul_fragment", SoulFragmentItem::new, new Item.Properties());

        // Onglets créatifs (la clé spéciale est volontairement absente : objet d'admin/butin, donné par commande)
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            entries.accept(GRAVE_KEY);
            entries.accept(DEATH_COMPASS);
            entries.accept(RECALL_TABLET);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries -> entries.accept(SOUL_FRAGMENT));
    }

    /** Crée et enregistre un objet ; depuis 1.21.2 l'id doit figurer dans les Properties avant la construction. */
    private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties props) {
        Identifier id = Identifier.fromNamespaceAndPath(MOD_ID, name);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Item item = factory.apply(props.setId(key));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }
}
