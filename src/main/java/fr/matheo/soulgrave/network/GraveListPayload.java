package fr.matheo.soulgrave.network;

import fr.matheo.soulgrave.death.data.DeathPoint;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * S2C : liste des points de mort du joueur (affichage uniquement ; le serveur décide de tout).
 * Taille bornée à {@link #MAX_ENTRIES} à la lecture ET à l'écriture.
 */
public record GraveListPayload(List<DeathPoint> points) implements CustomPacketPayload {
    /** Plafond de sécurité (maxDeathPoints est limité à 50 en config). */
    public static final int MAX_ENTRIES = 64;

    // API À VÉRIFIER : Identifier.fromNamespaceAndPath (anciennement ResourceLocation)
    public static final Type<GraveListPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("soulgrave", "grave_list"));

    public static final StreamCodec<RegistryFriendlyByteBuf, GraveListPayload> CODEC = StreamCodec.of(
            (RegistryFriendlyByteBuf buf, GraveListPayload p) -> {
                int n = Math.min(p.points().size(), MAX_ENTRIES);
                buf.writeVarInt(n);
                for (int i = 0; i < n; i++) DeathPoint.STREAM_CODEC.encode(buf, p.points().get(i));
            },
            (RegistryFriendlyByteBuf buf) -> {
                int n = buf.readVarInt();
                if (n < 0 || n > MAX_ENTRIES) throw new io.netty.handler.codec.DecoderException("Liste trop longue : " + n);
                List<DeathPoint> out = new ArrayList<>(n);
                for (int i = 0; i < n; i++) out.add(DeathPoint.STREAM_CODEC.decode(buf));
                return new GraveListPayload(List.copyOf(out));
            });

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
