package net.liukrast.ropeways.datagen.loot;

import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.neoforged.neoforge.registries.DeferredBlock;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class RopewaysBlockLootProvider extends BlockLootSubProvider {
    public RopewaysBlockLootProvider(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected void generate() {
        getKnownBlocks().forEach(this::dropSelf);
    }

    @Override
    protected @NotNull Iterable<Block> getKnownBlocks() {
        List<Block> blocks = new ArrayList<>();
        blocks.add(RopewaysBlocks.SHEAVE.get());
        blocks.add(RopewaysBlocks.CABLE_CAR_CONTROLS.get());
        blocks.add(RopewaysBlocks.CABLE_CAR_PRINTER.get());
        blocks.add(RopewaysBlocks.CABLE_OBSERVER.get());
        blocks.add(RopewaysBlocks.CABLE_SWITCH.get());
        blocks.add(RopewaysBlocks.TRANSFER_WHEEL.get());
        blocks.add(RopewaysBlocks.CABLE_SIGNAL_LINK.get());
        blocks.add(RopewaysBlocks.SNOW_GROOMER.get());
        blocks.add(RopewaysBlocks.SNOW_CANNON_TURRET.get());
        blocks.add(RopewaysBlocks.SNOW_CANNON.get());
        RopewaysBlocks.BULLWHEELS.values().stream().map(DeferredBlock::get).forEach(blocks::add);
        RopewaysBlocks.CABLE_GRIPS.values().stream().map(DeferredBlock::get).forEach(blocks::add);
        RopewaysBlocks.IRON_SEATS.values().stream().map(DeferredBlock::get).forEach(blocks::add);
        RopewaysBlocks.PISTE_MARKERS.values().stream().map(DeferredBlock::get).forEach(blocks::add);
        return blocks;
    }
}
