package fr.matheo.soulgrave.death.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * Un point de mort d'un joueur (contrat d'architecture : signature exacte).
 *
 * @param graveId   identifiant de la tombe
 * @param owner     UUID du propriétaire
 * @param dimension dimension de la tombe
 * @param pos       position de la tombe
 * @param gameTime  temps de jeu serveur à la mort
 * @param level     niveau de la tombe (1..5)
 * @param collected true si la tombe a déjà été récupérée
 */
public record DeathPoint(UUID graveId, UUID owner, ResourceKey<Level> dimension, BlockPos pos,
                         long gameTime, int level, boolean collected) {

    /** Codec de sauvegarde (SavedData). */
    public static final Codec<DeathPoint> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("graveId").forGetter(DeathPoint::graveId),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(DeathPoint::owner),
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(DeathPoint::dimension),
            BlockPos.CODEC.fieldOf("pos").forGetter(DeathPoint::pos),
            Codec.LONG.fieldOf("gameTime").forGetter(DeathPoint::gameTime),
            Codec.INT.optionalFieldOf("level", 1).forGetter(DeathPoint::level),
            Codec.BOOL.optionalFieldOf("collected", false).forGetter(DeathPoint::collected)
    ).apply(i, DeathPoint::new));

    /**
     * Codec réseau écrit à la main (7 champs : évite de dépendre de la taille max de StreamCodec.composite).
     * Utilisable dans n'importe quel buffer dérivé de FriendlyByteBuf.
     */
    public static final StreamCodec<FriendlyByteBuf, DeathPoint> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUUID(p.graveId());
                buf.writeUUID(p.owner());
                buf.writeResourceKey(p.dimension());
                buf.writeBlockPos(p.pos());
                buf.writeVarLong(p.gameTime());
                buf.writeVarInt(p.level());
                buf.writeBoolean(p.collected());
            },
            buf -> new DeathPoint(
                    buf.readUUID(),
                    buf.readUUID(),
                    buf.readResourceKey(net.minecraft.core.registries.Registries.DIMENSION),
                    buf.readBlockPos(),
                    buf.readVarLong(),
                    buf.readVarInt(),
                    buf.readBoolean()));

    /** Copie avec l'indicateur « récupérée » modifié. */
    public DeathPoint withCollected(boolean value) {
        return new DeathPoint(graveId, owner, dimension, pos, gameTime, level, value);
    }
}
