package net.liukrast.ropeways.datagen.tags;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

public class RopewaysBlockTagsProvider extends BlockTagsProvider {
    public RopewaysBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, @Nullable ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, Ropeways.CONSTANTS.getModId(), existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(BlockTags.MINEABLE_WITH_AXE).add(RopewaysBlocks.BULLWHEEL.get(), RopewaysBlocks.BULLWHEEL_STRUCTURE.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(RopewaysBlocks.SHEAVE.get(), RopewaysBlocks.ROPE_GRIP.get());
    }
}
