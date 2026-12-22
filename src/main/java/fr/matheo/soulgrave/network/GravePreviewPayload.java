package fr.matheo.soulgrave.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.UUID;

/**
 * S2C : aperçu (lecture seule) du contenu d'une tombe. La liste est tronquée côté serveur à
 * {@link #MAX_STACKS} piles (limite de taille de paquet) ; {@code totalStacks} indique le nombre réel.
 */
public record GravePreviewPayload(UUID graveId, String ownerName, int totalStacks, List<ItemStack> items)
        implements CustomPacketPayload {
    public static final int MAX_STACKS = 120;

    // API À VÉRIFIER : Identifier.fromNamespaceAndPath
    public static final Type<GravePreviewPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("soulgrave", "grave_preview"));

    // API À VÉRIFIER : ItemStack.OPTIONAL_LIST_STREAM_CODEC (liste de piles, vides autorisées)
    public static final StreamCodec<RegistryFriendlyByteBuf, GravePreviewPayload> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, GravePreviewPayload::graveId,
            ByteBufCodecs.STRING_UTF8, GravePreviewPayload::ownerName,
            ByteBufCodecs.VAR_INT, GravePreviewPayload::totalStacks,
            ItemStack.OPTIONAL_LIST_STREAM_CODEC, GravePreviewPayload::items,
            GravePreviewPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
