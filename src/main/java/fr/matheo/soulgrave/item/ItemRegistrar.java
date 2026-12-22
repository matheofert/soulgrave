package fr.matheo.soulgrave.item;

import fr.matheo.soulgrave.compat.Registrar;
import net.minecraft.core.component.DataComponents;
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

        GRAVE_KEY = Registrar.item("grave_key", GraveKeyItem::new,
                new Item.Properties().stacksTo(1).component(KeyBinding.TYPE, KeyBinding.EMPTY));
        MASTER_KEY = Registrar.item("master_key", MasterKeyItem::new,
                new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
        DEATH_COMPASS = Registrar.item("death_compass", DeathCompassItem::new,
                new Item.Properties().stacksTo(1)
                        .component(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.empty(), false)));
        RECALL_TABLET = Registrar.item("recall_tablet", RecallTabletItem::new,
                new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
        SOUL_FRAGMENT = Registrar.item("soul_fragment", SoulFragmentItem::new, new Item.Properties());

        // Onglets créatifs (la clé spéciale est volontairement absente : objet d'admin/butin, donné par commande)
        Registrar.addToTab(CreativeModeTabs.TOOLS_AND_UTILITIES, GRAVE_KEY, DEATH_COMPASS, RECALL_TABLET);
        Registrar.addToTab(CreativeModeTabs.INGREDIENTS, SOUL_FRAGMENT);
    }
}
