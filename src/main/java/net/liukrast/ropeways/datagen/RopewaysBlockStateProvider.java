package net.liukrast.ropeways.datagen;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.BullwheelBlock;
import net.liukrast.ropeways.world.level.block.CableCarControlsBlock;
import net.liukrast.ropeways.world.level.block.PisteMarkerBlock;
import net.liukrast.ropeways.world.level.block.SnowGroomerBlock;
import net.liukrast.ropeways.world.level.block.SnowCannonBlock;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;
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

        for (var b : RopewaysBlocks.PISTE_MARKERS.entrySet()) {
            ModelFile model = new ModelFile.ExistingModelFile(modLoc("block/piste_marker/" + b.getKey().getSerializedName()), models().existingFileHelper);
            MultiPartBlockStateBuilder builder = getMultipartBuilder(b.getValue().get()).part().modelFile(model).addModel().end();
            for (int layers = 1; layers <= SnowLayerBlock.MAX_HEIGHT; layers++) {
                String snow = layers == SnowLayerBlock.MAX_HEIGHT ? "block/snow_block" : "block/snow_height" + layers * 2;
                builder.part().modelFile(new ModelFile.UncheckedModelFile(mcLoc(snow))).addModel().condition(PisteMarkerBlock.SNOW, layers).end();
            }
        }

        getVariantBuilder(RopewaysBlocks.CABLE_CAR_CONTROLS.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(new ModelFile.ExistingModelFile(modLoc("block/cable_car_controls/" + (state.getValue(CableCarControlsBlock.POWERED) ? "powered" : "block")), models().existingFileHelper))
                .rotationY(((int) state.getValue(CableCarControlsBlock.FACING).toYRot() + 180) % 360)
                .build());

        simpleBlock(RopewaysBlocks.CABLE_CAR_DEPOT.get(), new ModelFile.ExistingModelFile(modLoc("block/cable_car_depot/block"), models().existingFileHelper));

        getVariantBuilder(RopewaysBlocks.SNOW_GROOMER.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(new ModelFile.ExistingModelFile(modLoc("block/snow_groomer/block"), models().existingFileHelper))
                .rotationY(((int) state.getValue(SnowGroomerBlock.FACING).toYRot() + 180) % 360)
                .build());

        ModelFile turret = new ModelFile.ExistingModelFile(modLoc("block/snow_cannon_turret/block"), models().existingFileHelper);
        getVariantBuilder(RopewaysBlocks.SNOW_CANNON_TURRET.get()).forAllStates(state -> ConfiguredModel.builder().modelFile(turret).build());

        getVariantBuilder(RopewaysBlocks.SNOW_CANNON.get()).forAllStates(state -> {
            Direction facing = state.getValue(SnowCannonBlock.FACING);
            return ConfiguredModel.builder()
                    .modelFile(new ModelFile.ExistingModelFile(modLoc("block/snow_cannon/block"), models().existingFileHelper))
                    .rotationX(facing == Direction.UP ? 270 : facing == Direction.DOWN ? 90 : 0)
                    .rotationY(facing.getAxis().isVertical() ? 0 : ((int) facing.toYRot() + 180) % 360)
                    .build();
        });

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
