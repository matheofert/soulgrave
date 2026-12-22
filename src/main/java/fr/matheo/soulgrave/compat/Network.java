package fr.matheo.soulgrave.compat;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Déclaration des paquets (noms Fabric changés en 26.1). L'envoi et la réception sont identiques partout. */
public final class Network {

    private Network() {}

    /** Type de paquet {@code soulgrave:<path>}. */
    public static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String path) {
        return new CustomPacketPayload.Type<>(Ids.mod(path));
    }

    /** Paquet serveur vers client. */
    public static <T extends CustomPacketPayload> void clientbound(CustomPacketPayload.Type<T> type,
                                                                   StreamCodec<RegistryFriendlyByteBuf, T> codec) {
        //? if >=26.1 {
        PayloadTypeRegistry.clientboundPlay().register(type, codec);
        //?} else {
        /*PayloadTypeRegistry.playS2C().register(type, codec);
        *///?}
    }

    /** Paquet client vers serveur. */
    public static <T extends CustomPacketPayload> void serverbound(CustomPacketPayload.Type<T> type,
                                                                   StreamCodec<RegistryFriendlyByteBuf, T> codec) {
        //? if >=26.1 {
        PayloadTypeRegistry.serverboundPlay().register(type, codec);
        //?} else {
        /*PayloadTypeRegistry.playC2S().register(type, codec);
        *///?}
    }
}
