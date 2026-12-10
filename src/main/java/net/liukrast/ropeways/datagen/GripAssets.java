package net.liukrast.ropeways.datagen;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.level.block.state.properties.GripStyle;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.client.model.generators.ModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public final class GripAssets {
    private static final ExistingFileHelper.ResourceType MODEL = new ExistingFileHelper.ResourceType(PackType.CLIENT_RESOURCES, ".json", "models");

    private GripAssets() {}

    public static String folder(GripStyle style) {
        return "block/cable_grip/" + style.getSerializedName() + "/";
    }

    public static ResourceLocation texture(ExistingFileHelper files, GripStyle style, DyeColor color) {
        ResourceLocation own = Ropeways.CONSTANTS.id(folder(style) + color.getSerializedName());
        return files.exists(own, ModelProvider.TEXTURE) ? own : Ropeways.CONSTANTS.id(folder(GripStyle.STANDARD) + color.getSerializedName());
    }

    public static ResourceLocation part(ExistingFileHelper files, GripStyle style, String part) {
        ResourceLocation own = Ropeways.CONSTANTS.id(folder(style) + part);
        return files.exists(own, MODEL) ? own : Ropeways.CONSTANTS.id(folder(GripStyle.STANDARD) + part);
    }
}
