package net.liukrast.ropeways.datagen;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class RopewaysItemModelProvider extends ItemModelProvider {
    public RopewaysItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, Ropeways.CONSTANTS.getModId(), existingFileHelper);
    }

    @Override
    protected void registerModels() {
        withExistingParent(RopewaysBlocks.ROPE_GRIP.getId().getPath(), modLoc("block/rope_grip_jaw"));
    }
}
