package net.liukrast.ropeways.world.level.block.entity;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class ValueBoxHits {
    private static final double DEPTH = 2 / 16d;
    private static final double MARGIN = .5 / 16d;

    private ValueBoxHits() {}

    public static boolean onFace(Vec3 offset, Vec3 localHit, Direction face, float scale) {
        Vec3 d = localHit.subtract(offset);
        double half = scale / 2 + MARGIN;
        for (Direction.Axis axis : Direction.Axis.values()) {
            double v = Math.abs(d.get(axis));
            if (v > (axis == face.getAxis() ? DEPTH : half)) return false;
        }
        return true;
    }
}
