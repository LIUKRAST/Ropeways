package net.liukrast.ropeways.world.level.ropeway;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SheaveCurve {
    public static final double MAX_LENGTH = 64;
    public static final double MIN_LENGTH = 2;
    public static final double MAX_SPACING = 2;
    public static final double MIN_SPACING = 1;
    public static final double MAX_DEFLECTION = Math.toRadians(45);
    public static final double MAX_GRADE = 1;
    private static final double HANDLE = 0.4;
    private static final double VALLEY_EPSILON = 1e-4;
    private static final int SAMPLES = 128;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    public record Shape(List<Vec3> centers, List<Vec3> axes) {
        public List<RopeNode> nodes(RopeNode controller, boolean reversed) {
            List<RopeNode> nodes = new ArrayList<>(centers.size());
            for (int i = 0; i < centers.size(); i++)
                nodes.add(new RopeNode(controller.pos(), centers.get(i), axes.get(i), controller.radius(), 1, false, 0, 0));
            if (reversed) Collections.reverse(nodes);
            return nodes;
        }
    }

    public enum Problem {
        TOO_SHORT("sheave_curve.too_short"),
        TOO_LONG("sheave_curve.too_long"),
        TOO_STEEP("sheave_curve.too_steep"),
        TOO_SHARP("sheave_curve.too_sharp");

        public final String key;

        Problem(String key) {
            this.key = key;
        }
    }

    public record Result(@Nullable Shape shape, @Nullable Problem problem) {}

    private SheaveCurve() {}

    public static Vec3 ropeDirection(Vec3 axis) {
        Vec3 t = axis.cross(UP);
        return t.lengthSqr() < 1e-8 ? Vec3.ZERO : t.normalize();
    }

    public record Neighbour(Vec3 center, boolean curved) {}

    public static Result compute(Vec3 a, Vec3 axisA, Vec3 b, Vec3 axisB) {
        return compute(a, axisA, 0, b, axisB, 0, null, null);
    }

    public static boolean valley(Vec3 outside, Vec3 end, Vec3 other) {
        return slope(end, other) > slope(outside, end) + VALLEY_EPSILON;
    }

    private static double slope(Vec3 from, Vec3 to) {
        double run = Math.hypot(to.x - from.x, to.z - from.z);
        return run < 1e-9 ? 0 : (to.y - from.y) / run;
    }

    private static double cableSide(@Nullable Neighbour neighbour, Vec3 end, Vec3 other) {
        if (neighbour == null || neighbour.curved()) return 1;
        return valley(neighbour.center(), end, other) ? -1 : 1;
    }

    public static Result compute(Vec3 a, Vec3 axisA, double radiusA, Vec3 b, Vec3 axisB, double radiusB, @Nullable Neighbour before, @Nullable Neighbour after) {
        Vec3 delta = b.subtract(a);
        Vec3 flat = new Vec3(delta.x, 0, delta.z);
        double chord = flat.length();
        if (chord < MIN_LENGTH) return new Result(null, Problem.TOO_SHORT);
        if (Math.abs(delta.y) > chord * MAX_GRADE) return new Result(null, Problem.TOO_STEEP);

        Vec3 tA = ropeDirection(axisA);
        Vec3 tB = ropeDirection(axisB);
        if (tA.lengthSqr() < 1e-8 || tB.lengthSqr() < 1e-8) return new Result(null, Problem.TOO_SHARP);
        if (tA.dot(flat) < 0) tA = tA.reverse();
        if (tB.dot(flat) < 0) tB = tB.reverse();

        double handle = chord * HANDLE;
        Vec3 p0 = new Vec3(a.x, 0, a.z);
        Vec3 p3 = new Vec3(b.x, 0, b.z);
        Vec3 p1 = p0.add(tA.scale(handle));
        Vec3 p2 = p3.subtract(tB.scale(handle));

        double[] lengths = new double[SAMPLES + 1];
        Vec3[] samples = new Vec3[SAMPLES + 1];
        Vec3[] tangents = new Vec3[SAMPLES + 1];
        double maxCurvature = 0;
        for (int i = 0; i <= SAMPLES; i++) {
            double t = (double) i / SAMPLES;
            samples[i] = bezier(p0, p1, p2, p3, t);
            Vec3 d1 = derivative(p0, p1, p2, p3, t);
            Vec3 d2 = second(p0, p1, p2, p3, t);
            double speed = d1.length();
            if (speed < 1e-6) return new Result(null, Problem.TOO_SHARP);
            tangents[i] = d1.scale(1 / speed);
            maxCurvature = Math.max(maxCurvature, Math.abs(d1.x * d2.z - d1.z * d2.x) / (speed * speed * speed));
            if (i > 0) lengths[i] = lengths[i - 1] + samples[i].distanceTo(samples[i - 1]);
        }
        double flatLength = lengths[SAMPLES];
        double length = Math.hypot(flatLength, delta.y);
        if (length > MAX_LENGTH) return new Result(null, Problem.TOO_LONG);

        double chordSlope = delta.y / flatLength;
        double slopeA = endSlope(before, a, b, true, chordSlope);
        double slopeB = endSlope(after, b, a, false, chordSlope);

        double cableA = a.y + cableSide(before, a, b) * radiusA;
        double cableB = b.y + cableSide(after, b, a) * radiusB;

        int segments = Math.max(1, Math.max(Mth.ceil(length / MAX_SPACING), Mth.ceil(maxCurvature * flatLength / MAX_DEFLECTION)));
        if (length / segments < MIN_SPACING - 1e-6) return new Result(null, Problem.TOO_SHARP);

        List<Vec3> centers = new ArrayList<>(segments - 1);
        List<Vec3> axes = new ArrayList<>(segments - 1);
        Vec3 previousAxis = axisA;
        int k = 1;
        for (int j = 1; j < segments; j++) {
            double target = flatLength * j / segments;
            while (k < SAMPLES && lengths[k] < target) k++;
            double span = lengths[k] - lengths[k - 1];
            double f = span < 1e-9 ? 0 : (target - lengths[k - 1]) / span;
            Vec3 point = samples[k - 1].lerp(samples[k], f);
            Vec3 tangent = tangents[k - 1].lerp(tangents[k], f).normalize();
            Vec3 axis = tangent.cross(UP).normalize();
            if (axis.dot(previousAxis) < 0) axis = axis.reverse();
            previousAxis = axis;
            centers.add(new Vec3(point.x, height((double) j / segments, cableA, cableB, slopeA * flatLength, slopeB * flatLength) - radiusA, point.z));
            axes.add(axis);
        }
        return new Result(new Shape(List.copyOf(centers), List.copyOf(axes)), null);
    }

    private static double endSlope(@Nullable Neighbour neighbour, Vec3 end, Vec3 other, boolean start, double chordSlope) {
        if (neighbour == null) return chordSlope;
        Vec3 n = neighbour.center();
        double near = Math.hypot(end.x - n.x, end.z - n.z);
        if (near < 1e-6) return chordSlope;
        double slope;
        if (neighbour.curved()) {
            double far = Math.hypot(other.x - end.x, other.z - end.z);
            slope = (start ? other.y - n.y : n.y - other.y) / (near + far);
        } else {
            slope = (start ? end.y - n.y : n.y - end.y) / near;
        }
        return Mth.clamp(slope, -MAX_GRADE, MAX_GRADE);
    }

    private static double height(double u, double y0, double y1, double m0, double m1) {
        double u2 = u * u, u3 = u2 * u;
        return (2 * u3 - 3 * u2 + 1) * y0 + (u3 - 2 * u2 + u) * m0 + (-2 * u3 + 3 * u2) * y1 + (u3 - u2) * m1;
    }

    private static Vec3 bezier(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, double t) {
        double u = 1 - t;
        return p0.scale(u * u * u).add(p1.scale(3 * u * u * t)).add(p2.scale(3 * u * t * t)).add(p3.scale(t * t * t));
    }

    private static Vec3 derivative(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, double t) {
        double u = 1 - t;
        return p1.subtract(p0).scale(3 * u * u).add(p2.subtract(p1).scale(6 * u * t)).add(p3.subtract(p2).scale(3 * t * t));
    }

    private static Vec3 second(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, double t) {
        double u = 1 - t;
        return p2.subtract(p1.scale(2)).add(p0).scale(6 * u).add(p3.subtract(p2.scale(2)).add(p1).scale(6 * t));
    }
}
