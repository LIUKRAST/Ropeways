package net.liukrast.ropeways.datagen;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.registry.RopewaysItems;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.model.generators.ItemModelBuilder;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.loaders.CompositeModelBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class RopewaysItemModelProvider extends ItemModelProvider {

    public RopewaysItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, Ropeways.CONSTANTS.getModId(), existingFileHelper);
    }

    @Override
    protected void registerModels() {
        for(var b : RopewaysBlocks.BULLWHEELS.entrySet()) {
            withExistingParent(BuiltInRegistries.BLOCK.getKey(b.getValue().get()).getPath(), modLoc("item/bullwheel"))
                    .customLoader(CompositeModelBuilder::begin)
                    .child("rotating", centredObj("block/bullwheel/small_rotating_" + b.getKey().getSerializedName()))
                    .child("base", centredObj("block/bullwheel/small_base_" + b.getKey().getSerializedName()))
                    .child("shaft", nested().parent(new ModelFile.ExistingModelFile(ResourceLocation.fromNamespaceAndPath("create", "block/shaft"), existingFileHelper)))
                    .end().guiLight(BlockModel.GuiLight.SIDE);
        }

        for(var b : RopewaysBlocks.CABLE_GRIPS.entrySet()) {
            String color = b.getKey().getSerializedName();
            withExistingParent(BuiltInRegistries.BLOCK.getKey(b.getValue().get()).getPath(), modLoc("item/cable_grip"))
                    .texture("particle", modLoc("block/cable_grip/standard/" + color))
                    .customLoader(CompositeModelBuilder::begin)
                    .child("arm", nested().parent(unchecked("block/cable_grip/standard/" + color + "_arm")))
                    .child("grip", nested().parent(unchecked("block/cable_grip/standard/" + color + "_grip")))
                    .end();
        }

        for (var b : RopewaysBlocks.PISTE_MARKERS.entrySet()) {
            String color = b.getKey().getSerializedName();
            withExistingParent(BuiltInRegistries.BLOCK.getKey(b.getValue().get()).getPath(), modLoc("item/piste_marker"))
                    .texture("particle", modLoc("block/piste_marker/" + color))
                    .customLoader(CompositeModelBuilder::begin)
                    .child("stick", nested().parent(unchecked("block/piste_marker/" + color)))
                    .child("panel", nested().parent(unchecked("block/piste_marker/" + color + "_panel")))
                    .end();
        }

        basicItem(RopewaysItems.CABLE.get());

        getBuilder("cable_car_controls").parent(unchecked("block/cable_car_controls/block"));
        getBuilder("cable_car_printer").parent(unchecked("block/cable_car_printer/off"));
        getBuilder("cable_observer").parent(unchecked("block/cable_observer/off"));
        getBuilder("cable_switch").parent(unchecked("block/cable_switch/off"));
        getBuilder("transfer_wheel").parent(unchecked("block/transfer_wheel"));
        getBuilder("cable_signal_link").parent(unchecked("block/cable_signal_link/transmitter"));
        getBuilder("snow_groomer").parent(unchecked("block/snow_groomer/item"));
        getBuilder("snow_cannon").parent(unchecked("block/snow_cannon/block"));
        withExistingParent("snow_cannon_turret", mcLoc("block/block"))
                .texture("particle", ResourceLocation.fromNamespaceAndPath("create", "block/andesite_casing"))
                .customLoader(CompositeModelBuilder::begin)
                .child("base", nested().parent(unchecked("block/snow_cannon_turret/block")))
                .child("swivel", nested().parent(unchecked("block/snow_cannon_turret/swivel")))
                .child("head", nested().parent(unchecked("block/snow_cannon_turret/head")))
                .end();

        for(var b : RopewaysBlocks.IRON_SEATS.entrySet()) {
            getBuilder(BuiltInRegistries.BLOCK.getKey(b.getValue().get()).getPath()).parent(unchecked("block/iron_seat/" + b.getKey().getSerializedName()));
        }
    }

    private ItemModelBuilder centredObj(String parent) {
        ItemModelBuilder child = nested().parent(unchecked(parent));
        child.rootTransforms().translation(0.5f, 0, 0.5f);
        return child;
    }

    private ModelFile unchecked(String path) {
        return new ModelFile.UncheckedModelFile(modLoc(path));
    }
}
