package fr.matheo.soulgrave.compat;

import fr.matheo.soulgrave.Soulgrave;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
import net.minecraft.resources.ResourceKey;

/**
 * Identifiants. Le type s'appelle {@code Identifier} depuis 1.21.11 et {@code ResourceLocation} avant : le reste du mod
 * ne le nomme jamais, il passe par ces méthodes (le type est déduit par le compilateur).
 */
public final class Ids {

    private Ids() {}

    // mod(path) : identifiant dans l'espace de noms du mod.
    // name(key) : texte « espace:chemin » d'une clé (dimension, table de butin...).
    //? if >=1.21.11 {
    public static Identifier mod(String path) {
        return Identifier.fromNamespaceAndPath(Soulgrave.MOD_ID, path);
    }

    public static String name(ResourceKey<?> key) {
        return key.identifier().toString();
    }
    //?} else {
    /*public static ResourceLocation mod(String path) {
        return ResourceLocation.fromNamespaceAndPath(Soulgrave.MOD_ID, path);
    }

    public static String name(ResourceKey<?> key) {
        return key.location().toString();
    }
    *///?}

    /** Clé de registre dans l'espace de noms du mod. */
    public static <T> ResourceKey<T> key(ResourceKey<? extends Registry<T>> registry, String path) {
        return ResourceKey.create(registry, mod(path));
    }

    /** Type de particule portant cet identifiant, ou {@code null} s'il est mal formé ou inconnu. */
    public static ParticleType<?> particleType(String id) {
        //? if >=1.21.11 {
        Identifier parsed = Identifier.tryParse(id);
        //?} else {
        /*ResourceLocation parsed = ResourceLocation.tryParse(id);
        *///?}
        if (parsed == null) {
            return null;
        }
        //? if >=1.21.2 {
        return BuiltInRegistries.PARTICLE_TYPE.getValue(parsed);
        //?} else {
        /*return BuiltInRegistries.PARTICLE_TYPE.get(parsed);
        *///?}
    }
}
