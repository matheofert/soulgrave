package fr.matheo.soulgrave.item;

import java.util.Optional;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * Composant d'objet {@code soulgrave:key_binding} : lie une clé de tombe.
 * <ul>
 *   <li>{@code boundOwner} : propriétaire (celui qui a gravé la clé) → ouvre toutes SES tombes ;</li>
 *   <li>{@code graveId} + {@code pos} : clé liée à UNE tombe précise (identifiant + position).</li>
 * </ul>
 * Si {@code graveId} est présent, il PRIME : la clé n'ouvre que cette tombe.
 */
public record KeyBinding(Optional<UUID> boundOwner, Optional<UUID> graveId, Optional<GlobalPos> pos) {

    /** Valeur « clé vierge ». */
    public static final KeyBinding EMPTY = new KeyBinding(Optional.empty(), Optional.empty(), Optional.empty());

    /** Codec de sauvegarde (champs optionnels : un composant vide reste valide). */
    public static final Codec<KeyBinding> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.optionalFieldOf("bound_owner").forGetter(KeyBinding::boundOwner),
            UUIDUtil.CODEC.optionalFieldOf("grave_id").forGetter(KeyBinding::graveId),
            GlobalPos.CODEC.optionalFieldOf("pos").forGetter(KeyBinding::pos)
    ).apply(i, KeyBinding::new));

    /** Codec réseau (le client affiche l'infobulle). */
    public static final StreamCodec<ByteBuf, KeyBinding> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), KeyBinding::boundOwner,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), KeyBinding::graveId,
            ByteBufCodecs.optional(GlobalPos.STREAM_CODEC), KeyBinding::pos,
            KeyBinding::new);

    /** Type de composant ; enregistré par {@link #register()} (appelé par ItemRegistrar). */
    public static final DataComponentType<KeyBinding> TYPE = DataComponentType.<KeyBinding>builder()
            .persistent(CODEC)
            .networkSynchronized(STREAM_CODEC)
            .build();

    /** Clé liée à un propriétaire (toutes ses tombes). */
    public static KeyBinding forOwner(UUID owner) {
        return new KeyBinding(Optional.of(owner), Optional.empty(), Optional.empty());
    }

    /** Clé liée à une tombe précise (et à son propriétaire). */
    public static KeyBinding forGrave(UUID owner, UUID graveId, GlobalPos pos) {
        return new KeyBinding(Optional.of(owner), Optional.of(graveId), Optional.of(pos));
    }

    /** Vrai si la clé n'est liée à rien. */
    public boolean isBlank() {
        return boundOwner.isEmpty() && graveId.isEmpty();
    }

    /**
     * Décision d'ouverture (PURE, testable) : cette clé ouvre-t-elle la tombe décrite ?
     * La dimension n'est pas fournie par le contrat : le {@code graveId} (UUID unique) fait foi,
     * la position sert de garde-fou supplémentaire.
     */
    public boolean opens(UUID targetGraveId, UUID targetOwner, BlockPos targetPos) {
        if (graveId.isPresent()) {
            if (!graveId.get().equals(targetGraveId)) {
                return false;
            }
            return pos.isEmpty() || pos.get().pos().equals(targetPos);
        }
        return boundOwner.isPresent() && boundOwner.get().equals(targetOwner);
    }

    /** Enregistre le type de composant dans le registre vanilla (une seule fois, au démarrage). */
    static void register() {
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                Identifier.fromNamespaceAndPath(ItemRegistrar.MOD_ID, "key_binding"), TYPE);
    }
}
