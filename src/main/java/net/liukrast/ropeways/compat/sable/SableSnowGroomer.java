package net.liukrast.ropeways.compat.sable;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.liukrast.ropeways.world.level.block.SnowGroomerBlock;
import net.liukrast.ropeways.world.level.block.SnowGrooming;
import net.liukrast.ropeways.world.level.block.entity.SnowGroomerBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.phys.Vec3;

public final class SableSnowGroomer {
    private static final double[] BLADE_SPAN = {-.45, 0, .45};
    private static final double BLADE_FRONT = .45;
    private static final double MAX_JUMP = 4;

    private SableSnowGroomer() {}

    public static void tick(SnowGroomerBlockEntity groomer, ServerSubLevel subLevel) {
        if (!(groomer.getLevel() instanceof ServerLevel level)) return;
        if (Sable.HELPER.getContaining(groomer) != subLevel) return;
        Direction facing = groomer.getBlockState().getValue(SnowGroomerBlock.FACING);
        Vec3 forward = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 side = Vec3.atLowerCornerOf(facing.getClockWise().getNormal());
        double blade = groomer.getBladeHeight() / (double) SnowLayerBlock.MAX_HEIGHT;
        Vec3 center = Vec3.atBottomCenterOf(groomer.getBlockPos()).add(0, blade, 0).add(forward.scale(BLADE_FRONT));
        Vec3[] previous = groomer.getLastBlade();
        Vec3[] current = new Vec3[BLADE_SPAN.length];
        Vec3[] from = new Vec3[BLADE_SPAN.length];
        int groomed = 0;
        for (int i = 0; i < BLADE_SPAN.length; i++) {
            current[i] = Sable.HELPER.projectOutOfSubLevel(level, center.add(side.scale(BLADE_SPAN[i])));
            from[i] = previous == null || previous[i].distanceTo(current[i]) > MAX_JUMP ? current[i] : previous[i];
            groomed += SnowGrooming.groomPath(level, from[i], current[i], 1 - blade);
        }
        if (groomed > 0) {
            int last = BLADE_SPAN.length - 1;
            Vec3 across = current[last].subtract(current[0]);
            SnowGrooming.softenPath(level, from[0], current[0], across.reverse());
            SnowGrooming.softenPath(level, from[last], current[last], across);
        }
        groomer.setLastBlade(current);
    }
}
