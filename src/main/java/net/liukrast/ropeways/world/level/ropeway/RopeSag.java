package net.liukrast.ropeways.world.level.ropeway;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class RopeSag {
    private static final int MIN_STEPS = 8;
    private static final double STEP = 2;

    private RopeSag() {}

    public static double depth(RopeNode from, RopeNode to, Vec3 a, Vec3 b) {
        if (from.slack() <= 0 || from.virtual() || to.virtual() || from.pos().equals(to.pos())) return 0;
        return from.slack() / 100d * Math.hypot(b.x - a.x, b.z - a.z);
    }

    public static Vec3 point(Vec3 a, Vec3 b, double depth, double t) {
        return a.lerp(b, t).subtract(0, 4 * depth * t * (1 - t), 0);
    }

    public static List<Vec3> inner(Vec3 a, Vec3 b, double depth) {
        if (depth <= 1e-4) return List.of();
        int steps = steps(a, b);
        List<Vec3> points = new ArrayList<>(steps - 1);
        for (int k = 1; k < steps; k++) points.add(point(a, b, depth, (double) k / steps));
        return points;
    }

    public static int steps(Vec3 a, Vec3 b) {
        return Math.max(MIN_STEPS, Mth.ceil(a.distanceTo(b) / STEP));
    }

    public static Vec3 leaving(Vec3 a, Vec3 b, double depth) {
        return depth <= 1e-4 ? b.subtract(a) : point(a, b, depth, 1d / steps(a, b)).subtract(a);
    }

    public static Vec3 arriving(Vec3 a, Vec3 b, double depth) {
        return depth <= 1e-4 ? b.subtract(a) : b.subtract(point(a, b, depth, 1 - 1d / steps(a, b)));
    }
}
