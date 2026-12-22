package fr.matheo.soulgrave.compat;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;

//? if >=1.21.6 {
import net.minecraft.world.level.storage.ValueInput;
//?} else {
/*import java.util.ArrayList;
import com.mojang.serialization.DynamicOps;
import fr.matheo.soulgrave.Soulgrave;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
*///?}

/** Lecture des données d'un BlockEntity, pendant de {@link DataWriter}. */
public final class DataReader {
    //? if >=1.21.6 {
    private final ValueInput input;

    DataReader(ValueInput input) {
        this.input = input;
    }

    public <T> Optional<T> read(String name, Codec<T> codec) {
        return input.read(name, codec);
    }

    // Lit entrée par entrée : une entrée devenue illisible (mod retiré) n'emporte pas les autres.
    public <T> List<T> readList(String name, Codec<T> codec) {
        return input.listOrEmpty(name, codec).stream().toList();
    }

    public int getIntOr(String name, int fallback) {
        return input.getIntOr(name, fallback);
    }

    public long getLongOr(String name, long fallback) {
        return input.getLongOr(name, fallback);
    }

    public boolean getBooleanOr(String name, boolean fallback) {
        return input.getBooleanOr(name, fallback);
    }

    public String getStringOr(String name, String fallback) {
        return input.getStringOr(name, fallback);
    }
    //?} else {
    /*private final CompoundTag tag;
    private final DynamicOps<Tag> ops;

    DataReader(CompoundTag tag, HolderLookup.Provider registries) {
        this.tag = tag;
        this.ops = registries.createSerializationContext(NbtOps.INSTANCE);
    }

    public <T> Optional<T> read(String name, Codec<T> codec) {
        Tag value = tag.get(name);
        return value == null ? Optional.empty() : parse(name, codec, value);
    }

    // Lit entrée par entrée : une entrée devenue illisible (mod retiré) n'emporte pas les autres.
    public <T> List<T> readList(String name, Codec<T> codec) {
        List<T> out = new ArrayList<>();
        if (tag.get(name) instanceof ListTag list) {
            for (Tag value : list) {
                parse(name, codec, value).ifPresent(out::add);
            }
        }
        return out;
    }

    private <T> Optional<T> parse(String name, Codec<T> codec, Tag value) {
        return codec.parse(ops, value)
                .resultOrPartial(error -> Soulgrave.LOGGER.error("Donnée « {} » illisible : {}", name, error));
    }

    public int getIntOr(String name, int fallback) {
        return read(name, Codec.INT).orElse(fallback);
    }

    public long getLongOr(String name, long fallback) {
        return read(name, Codec.LONG).orElse(fallback);
    }

    public boolean getBooleanOr(String name, boolean fallback) {
        return read(name, Codec.BOOL).orElse(fallback);
    }

    public String getStringOr(String name, String fallback) {
        return read(name, Codec.STRING).orElse(fallback);
    }
    *///?}
}
