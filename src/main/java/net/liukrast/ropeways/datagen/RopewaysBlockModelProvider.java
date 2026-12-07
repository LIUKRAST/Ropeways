package net.liukrast.ropeways.datagen;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.state.properties.BullwheelSize;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.model.generators.BlockModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class RopewaysBlockModelProvider extends BlockModelProvider {
    public RopewaysBlockModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, Ropeways.CONSTANTS.getModId(), existingFileHelper);
    }

    @Override
    protected void registerModels() {
        for(var b : RopewaysBlocks.IRON_SEATS.entrySet()) {
            withExistingParent("block/iron_seat/" + b.getKey().getSerializedName(), ResourceLocation.fromNamespaceAndPath("create", "block/seat"))
                    .texture("0", modLoc("block/iron_seat/bottom"))
                    .texture("1", ResourceLocation.fromNamespaceAndPath("create", "block/seat/top_" + b.getKey().getSerializedName()))
                    .texture("2", modLoc("block/iron_seat/side_" + b.getKey().getSerializedName()))
                    .texture("particle", ResourceLocation.fromNamespaceAndPath("create", "block/seat/top_" + b.getKey().getSerializedName()));
        }

        for(var b : RopewaysBlocks.ROPE_GRIPS.entrySet()) {
            withExistingParent("block/rope_grip/" + b.getKey().getSerializedName() + "_arm", modLoc("block/rope_grip/arm"))
                    .texture("0", modLoc("block/rope_grip/" + b.getKey().getSerializedName()))
                    .texture("particle", modLoc("block/rope_grip/" + b.getKey().getSerializedName()));

            withExistingParent("block/rope_grip/" + b.getKey().getSerializedName() + "_jaw", modLoc("block/rope_grip/jaw"))
                    .texture("0", modLoc("block/rope_grip/" + b.getKey().getSerializedName()))
                    .texture("particle", modLoc("block/rope_grip/" + b.getKey().getSerializedName()));
        }

        for(var b : RopewaysBlocks.BULLWHEELS.entrySet()) {
            for (BullwheelSize size : BullwheelSize.values()) {
                String prefix = "block/bullwheel/" + size.getSerializedName();
                withExistingParent(prefix + "_base_" + b.getKey().getSerializedName(), modLoc(prefix + "_base"))
                        .texture("texture", modLoc("block/bullwheel/" + b.getKey().getSerializedName()))
                        .texture("particle", modLoc("block/bullwheel/" + b.getKey().getSerializedName()));

                withExistingParent(prefix + "_rotating_" + b.getKey().getSerializedName(), modLoc(prefix + "_rotating"))
                        .texture("texture", modLoc("block/bullwheel/" + b.getKey().getSerializedName()))
                        .texture("particle", modLoc("block/bullwheel/" + b.getKey().getSerializedName()));
            }
        }
    }
}
