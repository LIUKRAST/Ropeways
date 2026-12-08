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

        for(var b : RopewaysBlocks.CABLE_GRIPS.entrySet()) {
            withExistingParent("block/cable_grip/" + b.getKey().getSerializedName() + "_arm", modLoc("block/cable_grip/arm"))
                    .texture("0", modLoc("block/cable_grip/" + b.getKey().getSerializedName()))
                    .texture("particle", modLoc("block/cable_grip/" + b.getKey().getSerializedName()));

            withExistingParent("block/cable_grip/" + b.getKey().getSerializedName() + "_jaw", modLoc("block/cable_grip/jaw"))
                    .texture("0", modLoc("block/cable_grip/" + b.getKey().getSerializedName()))
                    .texture("particle", modLoc("block/cable_grip/" + b.getKey().getSerializedName()));
        }

        for (var b : RopewaysBlocks.PISTE_MARKERS.entrySet()) {
            String color = b.getKey().getSerializedName();
            withExistingParent("block/piste_marker/" + color, modLoc("block/piste_marker/stick"))
                    .texture("0", modLoc("block/piste_marker/" + color))
                    .texture("particle", modLoc("block/piste_marker/" + color));

            withExistingParent("block/piste_marker/" + color + "_panel", modLoc("block/piste_marker/panel"))
                    .texture("0", modLoc("block/piste_marker/" + color))
                    .texture("particle", modLoc("block/piste_marker/" + color));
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
