package fr.matheo.soulgrave.network;

import fr.matheo.soulgrave.block.GraveBlockEntity;
import fr.matheo.soulgrave.death.data.DeathPointsData;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enregistrement des payloads et envoi côté serveur. Serveur-autoritaire : les requêtes client sont limitées
 * en fréquence et ne contiennent aucune donnée exploitable.
 */
public final class ModNetwork {
    /** Délai minimal entre deux requêtes de liste d'un même joueur (ticks serveur). */
    private static final int REQUEST_COOLDOWN_TICKS = 20;
    private static final Map<UUID, Integer> LAST_REQUEST = new ConcurrentHashMap<>();

    private ModNetwork() {}

    /** À appeler une fois dans {@code onInitialize}, des deux côtés (client et serveur dédié). */
    public static void registerPayloads() {
        // S2C
        PayloadTypeRegistry.clientboundPlay().register(GraveListPayload.TYPE, GraveListPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GravePreviewPayload.TYPE, GravePreviewPayload.CODEC);
        // C2S
        PayloadTypeRegistry.serverboundPlay().register(GraveListRequestPayload.TYPE, GraveListRequestPayload.CODEC);

        // Réception de la demande de liste (exécutée sur le thread serveur par Fabric API)
        ServerPlayNetworking.registerGlobalReceiver(GraveListRequestPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            MinecraftServer server = player.level().getServer();
            if (server == null) return;
            int now = server.getTickCount();
            Integer last = LAST_REQUEST.get(player.getUUID());
            if (last != null && now - last < REQUEST_COOLDOWN_TICKS) return; // anti-spam silencieux
            LAST_REQUEST.put(player.getUUID(), now);
            sendList(player);
        });
        // Nettoyage du limiteur à la déconnexion
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LAST_REQUEST.remove(handler.getPlayer().getUUID()));
    }

    /** Envoie au joueur sa liste de points de mort. */
    public static void sendList(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (server == null) return;
        var points = DeathPointsData.get(server).list(player.getUUID());
        ServerPlayNetworking.send(player, new GraveListPayload(points));
    }

    /** Envoie l'aperçu (lecture seule) d'une tombe : à n'appeler qu'après vérification d'accès côté serveur. */
    public static void sendPreview(ServerPlayer player, GraveBlockEntity be) {
        List<ItemStack> all = be.viewItems(); // copie en lecture seule (contrat lot A)
        List<ItemStack> shown = new ArrayList<>();
        for (ItemStack s : all) {
            if (s.isEmpty()) continue;
            if (shown.size() >= GravePreviewPayload.MAX_STACKS) break;
            shown.add(s.copy());
        }
        int total = 0;
        for (ItemStack s : all) if (!s.isEmpty()) total++;
        // Nom du propriétaire : celui mémorisé par la tombe (hors-ligne compris), sinon UUID abrégé.
        String ownerName = be.ownerName();
        if (ownerName == null || ownerName.isBlank()) {
            ownerName = be.owner().toString().substring(0, 8);
        }
        ServerPlayNetworking.send(player, new GravePreviewPayload(be.graveId(), ownerName, total, List.copyOf(shown)));
    }
}
