package net.liukrast.ropeways.world.level.ropeway;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public record RailCurve(List<Vec3> points, double[] nodeS) {
    private static final double STEP = 0.25;
    private static final double EPSILON = 1e-4;

    private record Arc(double x, double z, double tx, double tz, double chord, double angle, double length) {
        static Arc between(double x, double z, double tx, double tz, double toX, double toZ) {
            double cx = toX - x, cz = toZ - z, chord = Math.hypot(cx, cz);
            double angle = chord < EPSILON ? 0 : Math.atan2(tx * cz - tz * cx, tx * cx + tz * cz);
            double length = Math.abs(angle) < EPSILON ? chord : chord * angle / Math.sin(angle);
            return new Arc(x, z, tx, tz, chord, angle, length);
        }

        double[] at(double t) {
            double part = Math.abs(angle) < EPSILON ? t : Math.sin(angle * t) / Math.sin(angle);
            double cos = Math.cos(angle * t), sin = Math.sin(angle * t);
            return new double[]{x + (tx * cos - tz * sin) * chord * part, z + (tx * sin + tz * cos) * chord * part};
        }
    }

    public static RailCurve through(List<Vec3> nodes, Vec3[] tangents) {
        int n = nodes.size();
        List<Vec3> points = new ArrayList<>();
        double[] nodeS = new double[n];
        points.add(nodes.getFirst());
        double s = 0;
        Vec3[] directions = directions(nodes, tangents);
        for (int i = 0; i + 1 < n; i++) {
            for (Vec3 p : span(nodes.get(i), directions[i], nodes.get(i + 1), directions[i + 1])) {
                double d = p.distanceTo(points.getLast());
                if (d < 1e-6) continue;
                s += d;
                points.add(p);
            }
            nodeS[i + 1] = s;
        }
        return new RailCurve(List.copyOf(points), nodeS);
    }

    public static boolean turnsBack(@Nullable Vec3 before, Vec3 node, @Nullable Vec3 after, @Nullable Vec3 tangent) {
        if (tangent == null) return false;
        double in = before == null ? 0 : node.subtract(before).normalize().dot(tangent);
        double out = after == null ? 0 : after.subtract(node).normalize().dot(tangent);
        if (before == null || after == null) return false;
        return in * out < -EPSILON || Math.abs(in + out) < 0.05;
    }

    private static Vec3[] directions(List<Vec3> nodes, Vec3[] tangents) {
        int n = nodes.size();
        Vec3[] directions = new Vec3[n];
        for (int i = 0; i < n; i++) {
            Vec3 chord = unit(nodes.get(Math.min(n - 1, i + 1)).subtract(nodes.get(Math.max(0, i - 1))));
            Vec3 tangent = tangents[i] == null ? Vec3.ZERO : unit(tangents[i]);
            double along = tangent.dot(chord);
            directions[i] = Math.abs(along) < EPSILON ? chord : along < 0 ? tangent.reverse() : tangent;
        }
        for (int i = 0; i < n; i += Math.max(1, n - 1)) {
            Vec3 tangent = tangents[i] == null ? Vec3.ZERO : unit(tangents[i]);
            double facing = tangent.dot(directions[i == 0 ? 1 : n - 2]);
            if (Math.abs(tangent.dot(directions[i])) < EPSILON && Math.abs(facing) > EPSILON) directions[i] = facing > 0 ? tangent.reverse() : tangent;
        }
        return directions;
    }

    private static List<Vec3> span(Vec3 a, Vec3 ta, Vec3 b, Vec3 tb) {
        double flatA = Math.hypot(ta.x, ta.z), flatB = Math.hypot(tb.x, tb.z);
        double flat = Math.hypot(b.x - a.x, b.z - a.z);
        if (flat < 0.5 || flatA < 0.3 || flatB < 0.3) return hermite(a, ta, b, tb);
        List<Arc> arcs = arcs(a.x, a.z, ta.x / flatA, ta.z / flatA, b.x, b.z, tb.x / flatB, tb.z / flatB);
        double length = 0;
        for (Arc arc : arcs) length += arc.length;
        double slopeA = ta.y / flatA * length, slopeB = tb.y / flatB * length;
        int steps = Math.max(1, Mth.ceil(length / STEP));
        List<Vec3> points = new ArrayList<>();
        int current = 0;
        double passed = 0;
        for (int k = 1; k < steps; k++) {
            double t = (double) k / steps, at = t * length;
            while (current + 1 < arcs.size() && at > passed + arcs.get(current).length) passed += arcs.get(current++).length;
            double[] p = arcs.get(current).at(Math.min(1, (at - passed) / arcs.get(current).length));
            points.add(new Vec3(p[0], blend(a.y, slopeA, b.y, slopeB, t), p[1]));
        }
        points.add(b);
        return points;
    }

    private static List<Arc> arcs(double ax, double az, double tax, double taz, double bx, double bz, double tbx, double tbz) {
        double vx = bx - ax, vz = bz - az;
        double cross = tax * tbz - taz * tbx;
        List<Arc> arcs = new ArrayList<>();
        if (Math.abs(cross) > EPSILON) {
            double u = (vx * tbz - vz * tbx) / cross, w = (tax * vz - taz * vx) / cross;
            if (u > EPSILON && w > EPSILON) {
                double d = Math.min(u, w);
                double px = ax + tax * (u - d), pz = az + taz * (u - d), qx = bx - tbx * (w - d), qz = bz - tbz * (w - d);
                add(arcs, Arc.between(ax, az, tax, taz, px, pz));
                add(arcs, Arc.between(px, pz, tax, taz, qx, qz));
                add(arcs, Arc.between(qx, qz, tbx, tbz, bx, bz));
                return arcs;
            }
        }
        double along = vx * (tax + tbx) + vz * (taz + tbz), square = vx * vx + vz * vz;
        double spread = 2 * (1 - tax * tbx - taz * tbz);
        double d = spread > EPSILON ? (Math.sqrt(along * along + spread * square) - along) / spread
                : along > EPSILON ? square / (2 * along) : Math.sqrt(square) / 2;
        double mx = (ax + bx + d * (tax - tbx)) / 2, mz = (az + bz + d * (taz - tbz)) / 2;
        Arc first = Arc.between(ax, az, tax, taz, mx, mz);
        double turn = 2 * first.angle;
        double tx = tax * Math.cos(turn) - taz * Math.sin(turn), tz = tax * Math.sin(turn) + taz * Math.cos(turn);
        add(arcs, first);
        add(arcs, Arc.between(mx, mz, tx, tz, bx, bz));
        return arcs;
    }

    private static void add(List<Arc> arcs, Arc arc) {
        if (arc.length > EPSILON) arcs.add(arc);
    }

    private static List<Vec3> hermite(Vec3 a, Vec3 ta, Vec3 b, Vec3 tb) {
        double chord = a.distanceTo(b);
        int steps = Math.max(1, Mth.ceil(chord / STEP));
        List<Vec3> points = new ArrayList<>();
        for (int k = 1; k < steps; k++) {
            double t = (double) k / steps;
            points.add(new Vec3(blend(a.x, ta.x * chord, b.x, tb.x * chord, t), blend(a.y, ta.y * chord, b.y, tb.y * chord, t), blend(a.z, ta.z * chord, b.z, tb.z * chord, t)));
        }
        points.add(b);
        return points;
    }

    private static double blend(double a, double slopeA, double b, double slopeB, double t) {
        double t2 = t * t, t3 = t2 * t;
        return a * (2 * t3 - 3 * t2 + 1) + slopeA * (t3 - 2 * t2 + t) + b * (3 * t2 - 2 * t3) + slopeB * (t3 - t2);
    }

    private static Vec3 unit(Vec3 v) {
        double length = v.length();
        return length < 1e-9 ? Vec3.ZERO : v.scale(1 / length);
    }
}
