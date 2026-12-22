package fr.matheo.soulgrave.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Clé spéciale (rare) : ouvre la tombe de n'importe quel joueur. L'objet lui-même ne fait rien de dangereux :
 * la décision (config activée, cooldown, journal) est dans {@link KeyAccess#tryUseMasterKey}, appelée par le lot A
 * à l'ouverture effective. Un clic droit dans le vide affiche seulement si la clé est active.
 * Obtention : butin / craft configurable (data, lot D) — aucune recette codée en dur ici.
 */
public class MasterKeyItem extends Item {

    public MasterKeyItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            player.sendOverlayMessage(Component.translatable(ItemConfig.masterKeyEnabled()
                    ? "message.soulgrave.master_key.active" : "message.soulgrave.master_key.disabled"));
        }
        return InteractionResult.SUCCESS;
    }
}
