package net.liukrast.ropeways.datagen;

import net.minecraft.resources.ResourceLocation;
import net.liukrast.ropeways.world.level.block.TransferWheelBlock;
import net.liukrast.ropeways.world.level.block.CableSwitchBlock;
import net.liukrast.ropeways.world.level.block.CableObserverBlock;
import net.liukrast.ropeways.world.level.block.CableSignalLinkBlock;
import net.liukrast.ropeways.world.level.block.state.properties.GripStyle;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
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
import net.neoforged.neoforge.client.model.generators.ModelBuilder;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.HashMap;
import java.util.Map;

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
            String color = b.getKey().getSerializedName();
            getVariantBuilder(b.getValue().get()).forAllStates(state -> {
                GripStyle style = state.getValue(CableGripBlock.STYLE);
                ModelFile model = models().getBuilder(GripAssets.folder(style) + color)
                        .texture("particle", GripAssets.texture(models().existingFileHelper, style, b.getKey()));
                return ConfiguredModel.builder().modelFile(model).build();
            });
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

        ModelFile printerOn = new ModelFile.ExistingModelFile(modLoc("block/cable_car_printer/on"), models().existingFileHelper);
        ModelFile printerOff = new ModelFile.ExistingModelFile(modLoc("block/cable_car_printer/off"), models().existingFileHelper);
        getVariantBuilder(RopewaysBlocks.CABLE_CAR_PRINTER.get()).forAllStates(state -> {
            net.minecraft.core.Direction.Axis axis = state.getValue(net.liukrast.ropeways.world.level.block.CableCarPrinterBlock.AXIS);
            boolean active = state.getValue(net.liukrast.ropeways.world.level.block.CableCarPrinterBlock.ACTIVE);
            return ConfiguredModel.builder().modelFile(active ? printerOn : printerOff)
                    .rotationX(axis == net.minecraft.core.Direction.Axis.Y ? 90 : 0)
                    .rotationY(axis == net.minecraft.core.Direction.Axis.X ? 90 : 0)
                    .build();
        });

        ModelFile observerBase = models().getBuilder("block/cable_observer/base")
                .parent(new ModelFile.UncheckedModelFile(mcLoc("block/block")))
                .texture("particle", "#side")
                .element()
                .allFaces((face, builder) -> builder
                        .texture(face.getAxis() == Direction.Axis.Z ? "#front" : face.getAxis() == Direction.Axis.X ? "#side" : "#top")
                        .rotation(face.getAxis() == Direction.Axis.Y ? ModelBuilder.FaceRotation.CLOCKWISE_90 : ModelBuilder.FaceRotation.ZERO)
                        .cullface(face))
                .end();
        Map<String, ModelFile> observerModels = new HashMap<>();
        for (String[] variant : new String[][]{{"off", "top_off", "side_off"}, {"on", "top_on", "side_off"}, {"powered", "top_on", "side_on"}})
            observerModels.put(variant[0], models().getBuilder("block/cable_observer/" + variant[0])
                    .parent(observerBase)
                    .texture("front", modLoc("block/cable_observer/face"))
                    .texture("side", modLoc("block/cable_observer/" + variant[2]))
                    .texture("top", modLoc("block/cable_observer/" + variant[1])));

        getVariantBuilder(RopewaysBlocks.CABLE_OBSERVER.get()).forAllStates(state -> {
            Direction.Axis axis = state.getValue(CableObserverBlock.AXIS);
            String model = !state.getValue(CableObserverBlock.ACTIVE) ? "off" : state.getValue(CableObserverBlock.POWERED) ? "powered" : "on";
            return ConfiguredModel.builder()
                    .modelFile(observerModels.get(model))
                    .rotationX(axis == Direction.Axis.Y ? 90 : 0)
                    .rotationY(axis == Direction.Axis.X ? 90 : 0)
                    .build();
        });

        Map<String, ModelFile> switchModels = new HashMap<>();
        for (String[] variant : new String[][]{{"off", "andesite_casing"}, {"on", "brass_casing"}, {"powered", "railway_casing"}}) {
            ResourceLocation casing = ResourceLocation.fromNamespaceAndPath("create", "block/" + variant[1]);
            switchModels.put(variant[0], models().getBuilder("block/cable_switch/" + variant[0])
                    .parent(observerBase)
                    .texture("front", modLoc("block/cable_observer/face"))
                    .texture("side", casing)
                    .texture("top", casing));
        }
        getVariantBuilder(RopewaysBlocks.CABLE_SWITCH.get()).forAllStates(state -> {
            Direction.Axis axis = state.getValue(CableSwitchBlock.AXIS);
            String model = !state.getValue(CableSwitchBlock.ACTIVE) ? "off" : state.getValue(CableSwitchBlock.POWERED) ? "powered" : "on";
            return ConfiguredModel.builder()
                    .modelFile(switchModels.get(model))
                    .rotationX(axis == Direction.Axis.Y ? 90 : 0)
                    .rotationY(axis == Direction.Axis.X ? 90 : 0)
                    .build();
        });

        ModelFile wheelFrame = models().getBuilder("block/transfer_wheel")
                .parent(new ModelFile.UncheckedModelFile(mcLoc("block/block")))
                .texture("particle", "#casing")
                .texture("casing", ResourceLocation.fromNamespaceAndPath("create", "block/andesite_casing"))
                .element().from(0, 13, 0).to(16, 16, 16).allFaces((face, builder) -> builder.texture("#casing").cullface(face == Direction.DOWN ? null : face)).end()
                .element().from(2, 5, 1).to(14, 13, 3).allFaces((face, builder) -> builder.texture("#casing")).end()
                .element().from(2, 5, 13).to(14, 13, 15).allFaces((face, builder) -> builder.texture("#casing")).end();
        getVariantBuilder(RopewaysBlocks.TRANSFER_WHEEL.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(wheelFrame)
                .rotationY(state.getValue(TransferWheelBlock.HORIZONTAL_AXIS) == Direction.Axis.X ? 90 : 0)
                .build());

        getVariantBuilder(RopewaysBlocks.CABLE_SIGNAL_LINK.get()).forAllStates(state -> {
            Direction facing = state.getValue(CableSignalLinkBlock.FACING);
            String model = (state.getValue(CableSignalLinkBlock.RECEIVER) ? "receiver" : "transmitter")
                    + (state.getValue(CableSignalLinkBlock.POWERED) ? "_powered" : "");
            return ConfiguredModel.builder()
                    .modelFile(new ModelFile.ExistingModelFile(modLoc("block/cable_signal_link/" + model), models().existingFileHelper))
                    .rotationX(facing == Direction.DOWN ? 180 : facing.getAxis().isHorizontal() ? 90 : 0)
                    .rotationY(facing.getAxis().isVertical() ? 0 : ((int) facing.toYRot() + 180) % 360)
                    .build();
        });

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
