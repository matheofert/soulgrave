package fr.matheo.soulgrave.network;

import fr.matheo.soulgrave.compat.Network;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S : le client demande sa liste de tombes (sans donnée : le serveur identifie l'expéditeur). */
public record GraveListRequestPayload() implements CustomPacketPayload {
    public static final GraveListRequestPayload INSTANCE = new GraveListRequestPayload();

    public static final Type<GraveListRequestPayload> TYPE = Network.type("grave_list_request");

    public static final StreamCodec<RegistryFriendlyByteBuf, GraveListRequestPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
