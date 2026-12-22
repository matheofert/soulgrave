package fr.matheo.soulgrave.compat;

import net.minecraft.core.BlockPos;
//? if <1.21.6 {
/*import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
*///?}
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
//? if >=1.21.6 {
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
//?}

/**
 * BlockEntity dont la sauvegarde ({@link DataWriter} / {@link DataReader}) et le retrait passent par des méthodes
 * identiques sur toutes les versions. Les champs du mod ont la même forme partout ; les objets, eux, suivent le format
 * de la version de Minecraft, que son convertisseur ne met PAS à jour ici (voir docs/MULTIVERSION_CODE.md).
 */
public abstract class StoredBlockEntity extends BlockEntity {

    protected StoredBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected abstract void writeData(DataWriter out);

    protected abstract void readData(DataReader in);

    /** Le bloc disparaît (casse, commande, autre mod...). Appelé côté serveur, données encore présentes. */
    protected abstract void onRemoved(ServerLevel level, BlockPos pos);

    //? if >=1.21.6 {
    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        writeData(new DataWriter(output));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        readData(new DataReader(input));
    }
    //?} else {
    /*@Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeData(new DataWriter(tag, registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        readData(new DataReader(tag, registries));
    }
    *///?}

    //? if >=1.21.5 {
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        beforeRemoval(level, pos);
    }
    //?}

    /** Point de passage commun : {@code preRemoveSideEffects} depuis 1.21.5, {@code StoredBlock#onRemove} avant. */
    final void beforeRemoval(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            onRemoved(serverLevel, pos);
        }
    }
}
