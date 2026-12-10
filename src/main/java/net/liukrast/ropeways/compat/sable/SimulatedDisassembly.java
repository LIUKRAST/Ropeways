package net.liukrast.ropeways.compat.sable;

import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

final class SimulatedDisassembly {
    private SimulatedDisassembly() {}

    static void place(Level level, SubLevel subLevel, BlockPos anchor, BlockPos goal, Rotation rotation) {
        SimAssemblyHelper.disassembleSubLevel(level, subLevel, anchor, goal, rotation, true);
    }
}
