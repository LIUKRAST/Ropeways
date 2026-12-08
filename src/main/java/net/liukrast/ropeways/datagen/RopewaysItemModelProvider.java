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
                    .texture("particle", modLoc("block/cable_grip/" + color))
                    .customLoader(CompositeModelBuilder::begin)
                    .child("arm", nested().parent(unchecked("block/cable_grip/" + color + "_arm")))
                    .child("jaw", nested().parent(unchecked("block/cable_grip/" + color + "_jaw")))
                    .end();
        }

        basicItem(RopewaysItems.CABLE.get());

        getBuilder("cable_car_controls").parent(unchecked("block/cable_car_controls/block"));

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
