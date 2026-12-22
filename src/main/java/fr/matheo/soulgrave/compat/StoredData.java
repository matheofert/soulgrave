package fr.matheo.soulgrave.compat;

import java.util.function.Supplier;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;

//? if <1.21.5 {
/*import fr.matheo.soulgrave.Soulgrave;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
*///?}
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
//? if >=1.21.5 {
import net.minecraft.world.level.saveddata.SavedDataType;
//?}

/**
 * Données persistantes d'un monde décrites par un {@link Codec}. Depuis 1.21.5 Minecraft s'en charge
 * ({@code SavedDataType}) ; avant, cette classe fait elle-même la conversion en NBT, dans le même format.
 */
public abstract class StoredData extends SavedData {

    /** Encode ces données avec leur codec. */
    protected abstract <O> DataResult<O> encode(DynamicOps<O> ops);

    //? if <1.21.5 {
    /*@Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        encode(registries.createSerializationContext(NbtOps.INSTANCE))
                .resultOrPartial(error -> Soulgrave.LOGGER.error("Données {} mal sauvegardées : {}", getClass().getSimpleName(), error))
                .ifPresent(encoded -> {
                    if (encoded instanceof CompoundTag compound) {
                        tag.merge(compound);
                    }
                });
        return tag;
    }
    *///?}

    /**
     * Description d'un fichier de données. Fichier : {@code data/soulgrave/<path>.dat} depuis 26.1,
     * {@code data/soulgrave_<path>.dat} avant (les sous-dossiers n'étaient pas permis).
     */
    public static final class Type<T extends StoredData> {
        //? if >=1.21.5 {
        private final SavedDataType<T> type;
        //?} else {
        /*private final SavedData.Factory<T> factory;
        private final String file;
        *///?}

        public Type(String path, Supplier<T> constructor, Codec<T> codec) {
            // DataFixTypes null = pas de correcteur de données ; Fabric API rend ce null valide sur toutes les versions.
            //? if >=26.1 {
            this.type = new SavedDataType<>(Ids.mod(path), constructor, codec, null);
            //?} else if >=1.21.5 {
            /*this.type = new SavedDataType<>("soulgrave_" + path, constructor, codec, null);
            *///?} else {
            /*this.file = "soulgrave_" + path;
            this.factory = new SavedData.Factory<>(constructor, (tag, registries) ->
                    codec.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag)
                            .resultOrPartial(error -> Soulgrave.LOGGER.error("Données {} illisibles : {}", path, error))
                            .orElseGet(constructor), null);
            *///?}
        }

        /** Instance de ce monde, créée si absente. */
        public T get(ServerLevel level) {
            //? if >=1.21.5 {
            return level.getDataStorage().computeIfAbsent(type);
            //?} else {
            /*return level.getDataStorage().computeIfAbsent(factory, file);
            *///?}
        }
    }
}
