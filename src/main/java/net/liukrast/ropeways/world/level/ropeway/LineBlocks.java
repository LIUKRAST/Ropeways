package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.world.level.block.BullwheelBlock;
import net.liukrast.ropeways.world.level.block.BullwheelStructuralBlock;
import net.liukrast.ropeways.world.level.block.CableCarPrinterBlock;
import net.liukrast.ropeways.world.level.block.CableObserverBlock;
import net.liukrast.ropeways.world.level.block.CableSwitchBlock;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.block.TransferWheelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class LineBlocks {
    private LineBlocks() {}

    public static boolean contains(BlockState state) {
        Block block = state.getBlock();
        return block instanceof BullwheelBlock || block instanceof BullwheelStructuralBlock || block instanceof SheaveBlock
                || block instanceof CableSwitchBlock || block instanceof TransferWheelBlock
                || block instanceof CableObserverBlock || block instanceof CableCarPrinterBlock;
    }
}
