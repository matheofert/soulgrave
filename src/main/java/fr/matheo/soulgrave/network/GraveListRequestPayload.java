package fr.matheo.soulgrave.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** C2S : le client demande sa liste de tombes (sans donnée : le serveur identifie l'expéditeur). */
public record GraveListRequestPayload() implements CustomPacketPayload {
    public static final GraveListRequestPayload INSTANCE = new GraveListRequestPayload();

    // API À VÉRIFIER : Identifier.fromNamespaceAndPath
    public static final Type<GraveListRequestPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("soulgrave", "grave_list_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, GraveListRequestPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
