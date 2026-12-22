package fr.matheo.soulgrave.compat;

import java.util.List;

import com.mojang.serialization.Codec;

//? if >=1.21.6 {
import net.minecraft.world.level.storage.ValueOutput;
//?} else {
/*import com.mojang.serialization.DynamicOps;
import fr.matheo.soulgrave.Soulgrave;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
*///?}

/** Écriture des données d'un BlockEntity : {@code ValueOutput} depuis 1.21.6, NBT direct avant (même format). */
public final class DataWriter {
    //? if >=1.21.6 {
    private final ValueOutput output;

    DataWriter(ValueOutput output) {
        this.output = output;
    }

    public <T> void store(String name, Codec<T> codec, T value) {
        output.store(name, codec, value);
    }

    // Écrit entrée par entrée : une entrée en échec n'emporte pas les autres.
    public <T> void storeList(String name, Codec<T> codec, List<T> values) {
        ValueOutput.TypedOutputList<T> list = output.list(name, codec);
        for (T value : values) {
            list.add(value);
        }
    }

    public void putInt(String name, int value) {
        output.putInt(name, value);
    }

    public void putLong(String name, long value) {
        output.putLong(name, value);
    }

    public void putBoolean(String name, boolean value) {
        output.putBoolean(name, value);
    }

    public void putString(String name, String value) {
        output.putString(name, value);
    }
    //?} else {
    /*private final CompoundTag tag;
    private final DynamicOps<Tag> ops;

    DataWriter(CompoundTag tag, HolderLookup.Provider registries) {
        this.tag = tag;
        this.ops = registries.createSerializationContext(NbtOps.INSTANCE);
    }

    public <T> void store(String name, Codec<T> codec, T value) {
        codec.encodeStart(ops, value)
                .resultOrPartial(error -> Soulgrave.LOGGER.error("Champ « {} » non sauvegardé : {}", name, error))
                .ifPresent(encoded -> tag.put(name, encoded));
    }

    // Écrit entrée par entrée : une entrée en échec n'emporte pas les autres.
    public <T> void storeList(String name, Codec<T> codec, List<T> values) {
        ListTag list = new ListTag();
        for (T value : values) {
            codec.encodeStart(ops, value)
                    .resultOrPartial(error -> Soulgrave.LOGGER.error("Entrée de « {} » non sauvegardée ({}) : {}", name, value, error))
                    .ifPresent(list::add);
        }
        tag.put(name, list);
    }

    public void putInt(String name, int value) {
        store(name, Codec.INT, value);
    }

    public void putLong(String name, long value) {
        store(name, Codec.LONG, value);
    }

    public void putBoolean(String name, boolean value) {
        store(name, Codec.BOOL, value);
    }

    public void putString(String name, String value) {
        store(name, Codec.STRING, value);
    }
    *///?}
}
