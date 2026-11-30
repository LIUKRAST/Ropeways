package net.liukrast.ropeways.world.level.ropeway;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class RopeGeometry {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final double STRAIGHT = 1e-3;
    private static final double ARC_STEP = Math.PI / 24;

    private RopeGeometry() {}

    public record Wrap(Vec3 in, Vec3 out, Vec3 center, Vec3 radial, Vec3 side, double radius, double angle,
                       @Nullable List<Vec3> corners) {
        public double arcLength() {
            if (corners == null) return angle * radius;
            double length = 0;
            for (int i = 1; i < corners.size(); i++) length += corners.get(i).distanceTo(corners.get(i - 1));
            return length;
        }

        public Vec3 arcPoint(double t) {
            if (corners != null) return cornerPoint(t, false);
            double a = angle * t;
            return center.add(radial.scale(Math.cos(a) * radius)).add(side.scale(Math.sin(a) * radius));
        }

        public Vec3 arcTangent(double t) {
            if (corners != null) return cornerPoint(t, true);
            double a = angle * t;
            return side.scale(Math.cos(a)).subtract(radial.scale(Math.sin(a))).normalize();
        }

        public List<Vec3> arcSamples() {
            if (corners != null) return corners;
            int steps = Math.max(2, (int) Math.ceil(arcLength() * 2));
            List<Vec3> samples = new ArrayList<>(steps + 1);
            for (int i = 0; i <= steps; i++) samples.add(arcPoint((double) i / steps));
            return samples;
        }

        private Vec3 cornerPoint(double t, boolean tangent) {
            assert corners != null;
            double target = t * arcLength();
            for (int i = 1; i < corners.size(); i++) {
                Vec3 a = corners.get(i - 1), b = corners.get(i);
                double len = a.distanceTo(b);
                if (len < 1e-9) continue;
                if (target <= len || i == corners.size() - 1) {
                    if (tangent) return b.subtract(a).scale(1 / len);
                    return a.lerp(b, Math.min(1, target / len));
                }
                target -= len;
            }
            return tangent ? side : corners.getLast();
        }
    }

    public static boolean sameTrain(RopeNode a, RopeNode b) {
        if (a.driver() || b.driver()) return false;
        if (Math.abs(a.axis().dot(b.axis())) < 0.999) return false;
        BlockPos d = b.pos().subtract(a.pos());
        if (Math.abs(d.getX()) + Math.abs(d.getY()) + Math.abs(d.getZ()) != 1) return false;
        return Math.abs(Vec3.atLowerCornerOf(d).dot(a.axis())) < 1e-6;
    }

    public static int[] windings(List<RopeNode> nodes, boolean closed) {
        int n = nodes.size();
        int[] result = new int[n];
        if (n == 0) return result;

        int start = 0;
        boolean splitAll = false;
        if (closed) {
            start = -1;
            for (int i = 0; i < n && start < 0; i++)
                if (!sameTrain(nodes.get(Math.floorMod(i - 1, n)), nodes.get(i))) start = i;
            if (start < 0) {
                start = 0;
                splitAll = true;
            }
        }

        int k = 0;
        while (k < n) {
            int first = k;
            while (!splitAll && k + 1 < n && sameTrain(nodes.get((start + k) % n), nodes.get((start + k + 1) % n))) k++;
            int last = k;
            k++;

            RopeNode head = nodes.get((start + first) % n);
            RopeNode tail = nodes.get((start + last) % n);
            RopeNode before = closed || first > 0 ? nodes.get(Math.floorMod(start + first - 1, n)) : null;
            RopeNode after = closed || last < n - 1 ? nodes.get((start + last + 1) % n) : null;

            Vec3 trainDir = tail.center().subtract(head.center());
            Vec3 dirIn = before == null ? null : head.center().subtract(before.center());
            Vec3 dirOut = after == null ? null : after.center().subtract(tail.center());
            if (first != last) {
                if (dirIn == null) dirIn = trainDir;
                if (dirOut == null) dirOut = trainDir;
            } else {
                if (dirIn == null) dirIn = dirOut;
                if (dirOut == null) dirOut = dirIn;
            }

            int omega = dirIn == null ? 1 : winding(head, dirIn, dirOut);
            for (int i = first; i <= last; i++) {
                RopeNode node = nodes.get((start + i) % n);
                // sheaves of a train may face opposite ways: same rope side means opposite winding sign
                result[(start + i) % n] = node.axis().dot(head.axis()) < 0 ? -omega : omega;
            }
        }
        return result;
    }

    private static int winding(RopeNode node, Vec3 dirIn, Vec3 dirOut) {
        Vec3 a = node.axis();
        Vec3 in = flatten(dirIn, a);
        Vec3 out = flatten(dirOut, a);
        double li = in.length(), lo = out.length();
        if (li > 1e-6 && lo > 1e-6) {
            double cross = a.dot(in.cross(out)) / (li * lo);
            if (Math.abs(cross) > STRAIGHT) return cross > 0 ? 1 : -1;
        }
        if (node.driver()) return 1;

        // straight rope over a sheave: it rests on top of it, carrying the weight
        Vec3 dir = li > 1e-6 ? in.scale(1 / li) : lo > 1e-6 ? out.scale(1 / lo) : null;
        if (dir == null) return 1;
        Vec3 up = flatten(UP, a);
        up = up.subtract(dir.scale(up.dot(dir)));
        if (up.lengthSqr() < 1e-6) return 1;
        return dir.dot(a.cross(up)) >= 0 ? 1 : -1;
    }

    public static Wrap wrap(@Nullable RopeNode prev, RopeNode node, @Nullable RopeNode next, int omega) {
        Vec3 a = node.axis();
        Vec3 c = node.center();
        double r = node.radius();

        Vec3 relPrev = prev == null ? Vec3.ZERO : flatten(prev.center().subtract(c), a);
        Vec3 relNext = next == null ? Vec3.ZERO : flatten(next.center().subtract(c), a);
        if (relPrev.lengthSqr() < 1e-8) relPrev = relNext.lengthSqr() < 1e-8 ? anyPerpendicular(a) : relNext.scale(-1);
        if (relNext.lengthSqr() < 1e-8) relNext = relPrev.scale(-1);
        if (node.sides() > 0) return wrapPolygon(node, c.add(relPrev), c.add(relNext), omega);

        boolean trainIn = prev != null && sameTrain(prev, node);
        boolean trainOut = next != null && sameTrain(node, next);
        Vec3 in = trainIn ? alongside(c, a, r, relPrev.scale(-1), omega) : tangentPoint(c, a, r, relPrev, omega, true);
        Vec3 out = trainOut ? alongside(c, a, r, relNext, omega) : tangentPoint(c, a, r, relNext, omega, false);

        double angle = angle(c, a, in, out, omega);
        if (angle > Math.PI && trainIn != trainOut) {
            // the end of a train bending against the rest of it: the rope just rests on it instead of wrapping around
            if (trainOut) in = out;
            else out = in;
            angle = 0;
        }
        Vec3 radial = in.subtract(c).normalize();
        Vec3 side = a.cross(radial).scale(omega).normalize();
        return new Wrap(in, out, c, radial, side, r, angle, null);
    }

    private static Wrap wrapPolygon(RopeNode node, Vec3 from, Vec3 to, int omega) {
        Vec3 a = node.axis();
        Vec3 c = node.center();
        double r = cornerRadius(node);
        List<Vec3> corners = polygon(node);
        int n = corners.size();

        int in = -1, out = -1;
        Vec3 inPoint = null, outPoint = null;
        for (int k = 0; k < n; k++) {
            Vec3 v = corners.get(k);
            Vec3 tIn = tangentPoint(v, a, r, from.subtract(v), omega, true);
            if (clearOf(corners, a, r, from, tIn.subtract(from), omega)
                    && (inPoint == null || tIn.distanceToSqr(from) < inPoint.distanceToSqr(from))) {
                in = k;
                inPoint = tIn;
            }
            Vec3 tOut = tangentPoint(v, a, r, to.subtract(v), omega, false);
            if (clearOf(corners, a, r, tOut, to.subtract(tOut), omega)
                    && (outPoint == null || tOut.distanceToSqr(to) < outPoint.distanceToSqr(to))) {
                out = k;
                outPoint = tOut;
            }
        }
        if (in < 0) {
            in = closest(corners, from);
            inPoint = corners.get(in).add(corners.get(in).subtract(c).normalize().scale(r));
        }
        if (out < 0) {
            out = closest(corners, to);
            outPoint = corners.get(out).add(corners.get(out).subtract(c).normalize().scale(r));
        }

        List<Vec3> points = new ArrayList<>();
        points.add(inPoint);
        Vec3 current = inPoint;
        for (int k = in, steps = 0; steps <= n; steps++) {
            Vec3 v = corners.get(k);
            if (k == out) {
                addArc(points, v, a, r, current, outPoint, omega);
                break;
            }
            int next = Math.floorMod(k + omega, n);
            Vec3 normal = corners.get(next).subtract(v).cross(a).scale(omega).normalize().scale(r);
            addArc(points, v, a, r, current, v.add(normal), omega);
            current = corners.get(next).add(normal);
            points.add(current);
            k = next;
        }

        Vec3 radial = inPoint.subtract(c).normalize();
        Vec3 side = a.cross(radial).scale(omega).normalize();
        return new Wrap(inPoint, outPoint, c, radial, side, node.radius(), angle(c, a, inPoint, outPoint, omega), points);
    }

    private static void addArc(List<Vec3> points, Vec3 v, Vec3 a, double r, Vec3 start, Vec3 end, int omega) {
        if (r < 1e-6 || start.distanceToSqr(end) < 1e-12) {
            if (start.distanceToSqr(end) > 1e-12) points.add(end);
            return;
        }
        double angle = angle(v, a, start, end, omega);
        Vec3 radial = start.subtract(v).normalize();
        Vec3 side = a.cross(radial).scale(omega).normalize();
        int steps = Math.max(1, (int) Math.ceil(angle / ARC_STEP));
        for (int i = 1; i <= steps; i++) {
            double t = angle * i / steps;
            points.add(i == steps ? end : v.add(radial.scale(Math.cos(t) * r)).add(side.scale(Math.sin(t) * r)));
        }
    }

    private static double cornerRadius(RopeNode node) {
        return Mth.clamp(node.cornerRadius(), 0, node.radius() - 1e-3);
    }

    public static List<Vec3> polygon(RopeNode node) {
        Vec3 a = node.axis();
        Vec3 u = anyPerpendicular(a);
        Vec3 w = a.cross(u);
        int n = node.sides();
        double circumradius = (node.radius() - cornerRadius(node)) / Math.cos(Math.PI / n);
        List<Vec3> vertices = new ArrayList<>(n);
        for (int k = 0; k < n; k++) {
            double theta = Math.PI / n + Math.PI * 2 * k / n;
            vertices.add(node.center().add(u.scale(Math.cos(theta) * circumradius)).add(w.scale(Math.sin(theta) * circumradius)));
        }
        return vertices;
    }

    /**
     * Whether every corner circle lies on the winding side of the line through {@code origin} along {@code dir},
     * at least {@code r} away from it (touching is allowed)
     */
    private static boolean clearOf(List<Vec3> corners, Vec3 axis, double r, Vec3 origin, Vec3 dir, int omega) {
        double length = dir.length();
        if (length < 1e-9) return false;
        Vec3 d = dir.scale(1 / length);
        for (Vec3 v : corners)
            if (omega * axis.dot(d.cross(v.subtract(origin))) < r - 1e-6) return false;
        return true;
    }

    private static int closest(List<Vec3> vertices, Vec3 p) {
        int best = 0;
        for (int k = 1; k < vertices.size(); k++)
            if (vertices.get(k).distanceToSqr(p) < vertices.get(best).distanceToSqr(p)) best = k;
        return best;
    }

    private static double angle(Vec3 c, Vec3 a, Vec3 in, Vec3 out, int omega) {
        Vec3 radial = in.subtract(c).normalize();
        Vec3 side = a.cross(radial).scale(omega).normalize();
        Vec3 radialOut = out.subtract(c).normalize();
        double angle = Math.atan2(radialOut.dot(side), radialOut.dot(radial));
        if (angle < 0) angle += Math.PI * 2;
        if (angle > Math.PI * 2 - 1e-4) angle = 0;
        return angle;
    }

    private static Vec3 alongside(Vec3 c, Vec3 a, double r, Vec3 dir, int omega) {
        Vec3 radial = dir.normalize().cross(a).scale(omega);
        return c.add(radial.scale(r));
    }

    private static Vec3 tangentPoint(Vec3 c, Vec3 a, double r, Vec3 rel, int omega, boolean entry) {
        double d = rel.length();
        Vec3 u = rel.scale(1 / d);
        Vec3 w = a.cross(u);
        double beta = Math.acos(Math.min(1, r / d));
        Vec3 ext = c.add(rel);
        for (int sign = 1; sign >= -1; sign -= 2) {
            Vec3 radial = u.scale(Math.cos(beta)).add(w.scale(sign * Math.sin(beta)));
            Vec3 t = c.add(radial.scale(r));
            Vec3 travel = a.cross(radial).scale(omega);
            double dot = entry ? t.subtract(ext).dot(travel) : ext.subtract(t).dot(travel);
            if (dot > 0) return t;
        }
        return c.add(u.scale(r));
    }

    public static Vec3 flatten(Vec3 v, Vec3 axis) {
        return v.subtract(axis.scale(v.dot(axis)));
    }

    public static Vec3 anyPerpendicular(Vec3 axis) {
        Vec3 ref = Math.abs(axis.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        return axis.cross(ref).normalize();
    }
}
