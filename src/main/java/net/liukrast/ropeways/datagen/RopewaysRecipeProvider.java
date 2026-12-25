package net.liukrast.ropeways.datagen;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.api.data.recipe.MechanicalCraftingRecipeBuilder;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.registry.RopewaysItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.registries.DeferredBlock;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class RopewaysRecipeProvider extends RecipeProvider {
    public RopewaysRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(@NotNull RecipeOutput output) {
        MechanicalCraftingRecipeBuilder.shapedRecipe(RopewaysBlocks.BULLWHEELS.get(DyeColor.WHITE).get())
                .patternLine(" III ")
                .patternLine("I A I")
                .patternLine("IALAI")
                .patternLine("I A I")
                .patternLine(" III ")
                .key('I', AllItems.IRON_SHEET.get())
                .key('A', AllItems.ANDESITE_ALLOY.get())
                .key('L', AllBlocks.LARGE_COGWHEEL.get())
                .build(output, Ropeways.CONSTANTS.id("mechanical_crafting/bullwheel"));

        ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, RopewaysBlocks.SHEAVE.get(), 2)
                .pattern("ISI")
                .pattern(" A ")
                .define('I', AllItems.IRON_SHEET.get())
                .define('S', AllBlocks.SHAFT.get())
                .define('A', AllItems.ANDESITE_ALLOY.get())
                .unlockedBy("has_shaft", has(AllBlocks.SHAFT.get()))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.TRANSPORTATION, RopewaysItems.CABLE.get(), 4)
                .requires(Items.STRING, 3)
                .requires(Items.IRON_NUGGET)
                .unlockedBy("has_string", has(Items.STRING))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, RopewaysBlocks.CABLE_GRIPS.get(DyeColor.WHITE).get())
                .pattern("I I")
                .pattern(" A ")
                .define('I', AllItems.IRON_SHEET.get())
                .define('A', AllItems.ANDESITE_ALLOY.get())
                .unlockedBy("has_cable", has(RopewaysItems.CABLE.get()))
                .save(output, Ropeways.CONSTANTS.id("cable_grip"));

        for (DyeColor color : DyeColor.values()) {
            Item wool = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(color.getSerializedName() + "_wool"));
            ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, RopewaysBlocks.IRON_SEATS.get(color).get())
                    .pattern("W")
                    .pattern("I")
                    .define('W', wool)
                    .define('I', AllItems.IRON_SHEET.get())
                    .unlockedBy("has_wool", has(wool))
                    .save(output);
        }

        for (DyeColor color : DyeColor.values()) {
            ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, RopewaysBlocks.PISTE_MARKERS.get(color).get(), 4)
                    .pattern("D")
                    .pattern("S")
                    .pattern("S")
                    .define('D', DyeItem.byColor(color))
                    .define('S', Items.STICK)
                    .unlockedBy("has_dye", has(DyeItem.byColor(color)))
                    .save(output);
        }

        ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, RopewaysBlocks.CABLE_CAR_CONTROLS.get())
                .requires(AllBlocks.REDSTONE_LINK.get())
                .requires(ItemTags.BUTTONS)
                .requires(AllItems.ANDESITE_ALLOY.get())
                .unlockedBy("has_redstone_link", has(AllBlocks.REDSTONE_LINK.get()))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.TRANSPORTATION, RopewaysBlocks.CABLE_CAR_PRINTER.get())
                .requires(AllBlocks.SCHEMATICANNON.get())
                .requires(AllBlocks.ANDESITE_CASING.get())
                .requires(RopewaysBlocks.CABLE_GRIPS.get(DyeColor.WHITE).get())
                .unlockedBy("has_schematicannon", has(AllBlocks.SCHEMATICANNON.get()))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, RopewaysBlocks.CABLE_OBSERVER.get())
                .requires(AllBlocks.ANDESITE_CASING.get())
                .requires(Items.OBSERVER)
                .requires(RopewaysItems.CABLE.get())
                .unlockedBy("has_cable", has(RopewaysItems.CABLE.get()))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, RopewaysBlocks.CABLE_SWITCH.get())
                .requires(AllBlocks.BRASS_CASING.get())
                .requires(Items.LEVER)
                .requires(RopewaysItems.CABLE.get())
                .unlockedBy("has_cable", has(RopewaysItems.CABLE.get()))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.TRANSPORTATION, RopewaysBlocks.TRANSFER_WHEEL.get(), 2)
                .requires(AllBlocks.ANDESITE_CASING.get())
                .requires(AllBlocks.SHAFT.get())
                .requires(Items.DRIED_KELP)
                .requires(Items.DRIED_KELP)
                .unlockedBy("has_cable", has(RopewaysItems.CABLE.get()))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, RopewaysBlocks.CABLE_SIGNAL_LINK.get())
                .requires(AllBlocks.REDSTONE_LINK.get())
                .requires(RopewaysItems.CABLE.get())
                .unlockedBy("has_redstone_link", has(AllBlocks.REDSTONE_LINK.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, RopewaysBlocks.SNOW_GROOMER.get())
                .pattern("P")
                .pattern("I")
                .pattern("S")
                .define('P', AllBlocks.MECHANICAL_PLOUGH.get())
                .define('I', AllItems.BRASS_SHEET.get())
                .define('S', Items.IRON_SHOVEL)
                .unlockedBy("has_mechanical_plough", has(AllBlocks.MECHANICAL_PLOUGH.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, RopewaysBlocks.SNOW_CANNON.get())
                .pattern("P")
                .pattern("F")
                .pattern("C")
                .define('P', AllItems.PROPELLER.get())
                .define('F', AllBlocks.FLUID_PIPE.get())
                .define('C', AllBlocks.ANDESITE_CASING.get())
                .unlockedBy("has_propeller", has(AllItems.PROPELLER.get()))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, RopewaysBlocks.SNOW_CANNON_TURRET.get())
                .requires(RopewaysBlocks.SNOW_CANNON.get())
                .requires(AllBlocks.TURNTABLE.get())
                .unlockedBy("has_snow_cannon", has(RopewaysBlocks.SNOW_CANNON.get()))
                .save(output);

        dyeing(output, RopewaysBlocks.BULLWHEELS, "bullwheel");
        dyeing(output, RopewaysBlocks.CABLE_GRIPS, "cable_grip");
        dyeing(output, RopewaysBlocks.IRON_SEATS, "iron_seat");
        dyeing(output, RopewaysBlocks.PISTE_MARKERS, "piste_marker");
    }

    private static void dyeing(RecipeOutput output, Map<DyeColor, ? extends DeferredBlock<?>> blocks, String name) {
        Ingredient any = Ingredient.of(blocks.values().stream().map(DeferredBlock::get).toArray(ItemLike[]::new));
        for (DyeColor color : DyeColor.values()) {
            ShapelessRecipeBuilder.shapeless(RecipeCategory.DECORATIONS, blocks.get(color).get())
                    .requires(any)
                    .requires(DyeItem.byColor(color))
                    .unlockedBy("has_" + name, has(blocks.get(DyeColor.WHITE).get()))
                    .save(output, Ropeways.CONSTANTS.id("dyeing/" + color.getSerializedName() + "_" + name));
        }
    }
}
