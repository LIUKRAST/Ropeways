package net.liukrast.ropeways.datagen;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.BullwheelBlock;
import net.liukrast.ropeways.world.level.block.CableCarControlsBlock;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class RopewaysBlockStateProvider extends BlockStateProvider {
    public RopewaysBlockStateProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, Ropeways.CONSTANTS.getModId(), existingFileHelper);
    }

    @Override
    protected void registerStatesAndModels() {
        for(var b : RopewaysBlocks.IRON_SEATS.entrySet()) {
            simpleBlock(b.getValue().get(), ConfiguredModel.builder()
                    .modelFile(new ModelFile.ExistingModelFile(modLoc("block/iron_seat/" + b.getKey().getSerializedName()), models().existingFileHelper))
                    .build());
        }

        for (var b : RopewaysBlocks.CABLE_GRIPS.entrySet()) {
            ModelFile model = models().getBuilder("block/cable_grip/" + b.getKey().getSerializedName())
                    .texture("particle", modLoc("block/cable_grip/" + b.getKey().getSerializedName()));
            getVariantBuilder(b.getValue().get()).forAllStates(state -> ConfiguredModel.builder().modelFile(model).build());
        }

        getVariantBuilder(RopewaysBlocks.CABLE_CAR_CONTROLS.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(new ModelFile.ExistingModelFile(modLoc("block/cable_car_controls/" + (state.getValue(CableCarControlsBlock.POWERED) ? "powered" : "block")), models().existingFileHelper))
                .rotationY(((int) state.getValue(CableCarControlsBlock.FACING).toYRot() + 180) % 360)
                .build());

        for (var b : RopewaysBlocks.BULLWHEELS.entrySet()) {
            getVariantBuilder(b.getValue().get()).forAllStatesExcept(state -> {
                Direction.Axis axis = state.getValue(BlockStateProperties.AXIS);
                ModelFile model = new ModelFile.ExistingModelFile(
                        modLoc("block/bullwheel/" + state.getValue(BullwheelBlock.SIZE).getSerializedName() + "_base_" + b.getKey().getSerializedName()),
                        models().existingFileHelper);
                ConfiguredModel.Builder<?> builder = ConfiguredModel.builder().modelFile(model);

                switch (axis) {
                    case X -> builder.rotationX(90).rotationY(90);
                    case Z -> builder.rotationX(90);
                }
                return builder.build();
            });
        }
    }
}
