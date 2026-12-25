package net.liukrast.ropeways.datagen.tags;

import com.simibubi.create.AllTags;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredBlock;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

public class RopewaysBlockTagsProvider extends BlockTagsProvider {
    public RopewaysBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, @Nullable ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, Ropeways.CONSTANTS.getModId(), existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(BlockTags.MINEABLE_WITH_AXE).add(RopewaysBlocks.BULLWHEEL_STRUCTURE.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(RopewaysBlocks.BULLWHEELS.values().stream().map(DeferredBlock::get).toArray(Block[]::new));
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(RopewaysBlocks.CABLE_GRIPS.values().stream().map(DeferredBlock::get).toArray(Block[]::new));
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(RopewaysBlocks.IRON_SEATS.values().stream().map(DeferredBlock::get).toArray(Block[]::new));
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(RopewaysBlocks.SHEAVE.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(RopewaysBlocks.CABLE_CAR_CONTROLS.get(), RopewaysBlocks.CABLE_CAR_PRINTER.get(),
                RopewaysBlocks.CABLE_OBSERVER.get(), RopewaysBlocks.CABLE_SIGNAL_LINK.get(), RopewaysBlocks.CABLE_SWITCH.get(), RopewaysBlocks.TRANSFER_WHEEL.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(RopewaysBlocks.SNOW_GROOMER.get(), RopewaysBlocks.SNOW_CANNON_TURRET.get(), RopewaysBlocks.SNOW_CANNON.get());
        tag(BlockTags.MINEABLE_WITH_AXE).add(RopewaysBlocks.SNOW_GROOMER.get());
        tag(AllTags.AllBlockTags.SEATS.tag).add(RopewaysBlocks.IRON_SEATS.values().stream().map(DeferredBlock::get).toArray(Block[]::new));
    }
}
