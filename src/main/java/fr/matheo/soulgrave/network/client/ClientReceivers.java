package fr.matheo.soulgrave.network.client;

import fr.matheo.soulgrave.compat.Ids;
import fr.matheo.soulgrave.compat.Players;
import fr.matheo.soulgrave.death.data.DeathPoint;
import fr.matheo.soulgrave.network.GraveListPayload;
import fr.matheo.soulgrave.network.GraveListRequestPayload;
import fr.matheo.soulgrave.network.GravePreviewPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Receveurs réseau CÔTÉ CLIENT UNIQUEMENT (ne jamais charger depuis le serveur dédié).
 * Ils ne font qu'afficher : aucune décision de jeu n'est prise ici.
 */
public final class ClientReceivers {
    /** Dernière liste reçue (cache lecture seule pour d'éventuels écrans/HUD). */
    private static volatile List<DeathPoint> lastList = List.of();
    /** Vrai si la liste attendue doit être affichée dans le chat (après {@link #requestList()}). */
    private static volatile boolean displayNextList = false;

    private ClientReceivers() {}

    /** Appelé par {@code SoulgraveClient.onInitializeClient}. */
    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(GraveListPayload.TYPE, (payload, context) -> {
            lastList = payload.points();
            if (displayNextList) {
                displayNextList = false;
                showList(context.client(), payload.points());
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(GravePreviewPayload.TYPE, (payload, context) ->
                showPreview(context.client(), payload));
    }

    /** Demande la liste au serveur et l'affichera dans le chat à réception. */
    public static void requestList() {
        displayNextList = true;
        ClientPlayNetworking.send(GraveListRequestPayload.INSTANCE);
    }

    /** Dernière liste connue (jamais null). */
    public static List<DeathPoint> lastList() { return lastList; }

    // ------------------------------------------------------------------ Affichage

    private static void showList(Minecraft mc, List<DeathPoint> points) {
        if (mc.player == null) return;
        if (points.isEmpty()) {
            Players.chat(mc.player, Component.translatable("soulgrave.client.list.empty"));
            return;
        }
        Players.chat(mc.player, Component.translatable("soulgrave.client.list.header", points.size()));
        int n = 1;
        for (DeathPoint p : points) {
            Players.chat(mc.player, Component.translatable("soulgrave.client.list.entry",
                    n++, Ids.name(p.dimension()), p.pos().getX(), p.pos().getY(), p.pos().getZ(), p.level(),
                    Component.translatable(p.collected() ? "soulgrave.command.entry.collected" : "soulgrave.command.entry.pending")));
        }
    }

    /** Aperçu : résumé groupé par type d'objet (top 10) dans le chat — pas d'écran custom en v1. */
    private static void showPreview(Minecraft mc, GravePreviewPayload payload) {
        if (mc.player == null) return;
        Map<Component, Integer> counts = new LinkedHashMap<>();
        for (ItemStack s : payload.items()) {
            if (s.isEmpty()) continue;
            counts.merge(s.getHoverName(), s.getCount(), Integer::sum);
        }
        Players.chat(mc.player, Component.translatable("soulgrave.client.preview.header",
                payload.ownerName(), payload.totalStacks()));
        int shown = 0;
        for (Map.Entry<Component, Integer> e : counts.entrySet()) {
            if (shown++ >= 10) {
                Players.chat(mc.player, Component.translatable("soulgrave.client.preview.more", counts.size() - 10));
                break;
            }
            Players.chat(mc.player, Component.translatable("soulgrave.client.preview.line", e.getValue(), e.getKey()));
        }
        if (payload.totalStacks() > payload.items().size()) {
            Players.chat(mc.player, Component.translatable("soulgrave.client.preview.truncated",
                    payload.totalStacks() - payload.items().size()));
        }
    }
}
