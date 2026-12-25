package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.RopewaysConfig;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RopePath {
    public static final double HEADING_WINDOW = 1.5;
    public static final double DIRECTION_WINDOW = 0.75;
    private static final double MIN_HORIZONTAL = 0.25;
    private static final double HEADING_STEP = 0.25;
    private static final int CACHE_SIZE = 64;
    private static final Map<Key, RopePath> CACHE = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, RopePath> eldest) {
            return size() > CACHE_SIZE;
        }
    };

    private final List<Piece> pieces = new ArrayList<>();
    private final List<RopeGeometry.Wrap> wraps = new ArrayList<>();
    private double[] starts = new double[0];
    private int[] nodePieces = new int[0];
    private boolean[] nodeArcs = new boolean[0];
    private double[] nodeS = new double[0];
    private double cycle;
    private double length;
    private float minFactor = 1;
    private double spacingFactor = 1;
    @Nullable private Vec3[] headings = new Vec3[0];
    private double headingStep = 1;
    private boolean open;

    private record Key(List<RopeNode> nodes, double stationRamp) {}

    public interface Piece {
        double length();
        float factor();
        Vec3 point(double t);
        Vec3 tangent(double t);
    }

    public record Line(Vec3 a, Vec3 b, float factor) implements Piece {
        public double length() { return a.distanceTo(b); }
        public Vec3 point(double t) { return a.lerp(b, t); }
        public Vec3 tangent(double t) { return b.subtract(a).normalize(); }
    }

    public record Arc(RopeGeometry.Wrap wrap, float factor) implements Piece {
        public double length() { return wrap.arcLength(); }
        public Vec3 point(double t) { return wrap.arcPoint(t); }
        public Vec3 tangent(double t) { return wrap.arcTangent(t); }
    }

    public static RopePath build(List<RopeNode> nodes) {
        Key key = new Key(List.copyOf(nodes), RopewaysConfig.stationRamp());
        synchronized (CACHE) {
            return CACHE.computeIfAbsent(key, k -> compute(k.nodes()));
        }
    }

    public static RopePath open(List<Vec3> points) {
        RopePath path = new RopePath();
        path.open = true;
        for (int i = 0; i + 1 < points.size(); i++) path.pieces.add(new Line(points.get(i), points.get(i + 1), 1));
        path.bake();
        path.bakeHeadings();
        return path;
    }

    public boolean horizontallyClear(Vec3 pos, double radius) {
        double limit = radius * radius;
        for (Piece piece : pieces) {
            int steps = piece instanceof Line ? 1 : 8;
            for (int k = 0; k < steps; k++) {
                Vec3 a = piece.point((double) k / steps), b = piece.point((double) (k + 1) / steps);
                double dx = b.x - a.x, dz = b.z - a.z, l2 = dx * dx + dz * dz;
                double t = l2 < 1e-9 ? 0 : Mth.clamp(((pos.x - a.x) * dx + (pos.z - a.z) * dz) / l2, 0, 1);
                if (Mth.square(a.x + dx * t - pos.x) + Mth.square(a.z + dz * t - pos.z) < limit) return false;
            }
        }
        return true;
    }

    private static RopePath compute(List<RopeNode> nodes) {
        RopePath path = new RopePath();
        int n = nodes.size();
        if (n < 2) return path;

        int[] windings = RopeGeometry.windings(nodes, true);
        for (int i = 0; i < n; i++) {
            RopeNode prev = nodes.get(Math.floorMod(i - 1, n));
            RopeNode next = nodes.get((i + 1) % n);
            path.wraps.add(RopeGeometry.wrap(prev, nodes.get(i), next, windings[i]));
        }

        path.nodePieces = new int[n];
        path.nodeArcs = new boolean[n];
        for (int i = 0; i < n; i++) {
            RopeNode node = nodes.get(i);
            RopeNode next = nodes.get((i + 1) % n);
            RopeGeometry.Wrap wrap = path.wraps.get(i);
            path.nodePieces[i] = path.pieces.size();
            path.nodeArcs[i] = wrap.arcLength() > 1e-4;
            if (path.nodeArcs[i]) path.pieces.add(new Arc(wrap, node.speedFactor()));
            Vec3 out = wrap.out(), in = path.wraps.get((i + 1) % n).in();
            path.addSpan(out, in, node.speedFactor(), next.speedFactor(), RopeSag.depth(node, next, out, in));
        }
        path.bake();
        path.bakeHeadings();
        return path;
    }

    private void addSpan(Vec3 a, Vec3 b, float fromFactor, float toFactor, double sag) {
        double len = a.distanceTo(b);
        if (len < 1e-4) return;
        boolean even = fromFactor >= 1 && toFactor >= 1, flat = sag <= 1e-4;
        if (even && flat) {
            pieces.add(new Line(a, b, 1));
            return;
        }
        int steps = even ? RopeSag.steps(a, b) : Math.max(1, Mth.ceil(len * 2));
        for (int k = 0; k < steps; k++) {
            double t0 = (double) k / steps, t1 = (double) (k + 1) / steps;
            double mid = (t0 + t1) / 2 * len;
            float f = Math.min(ramp(fromFactor, mid), ramp(toFactor, len - mid));
            pieces.add(flat ? new Line(a.lerp(b, t0), a.lerp(b, t1), f) : new Line(RopeSag.point(a, b, sag, t0), RopeSag.point(a, b, sag, t1), f));
        }
    }

    private static float ramp(float factor, double distance) {
        double ramp = RopewaysConfig.stationRamp();
        if (distance >= ramp) return 1;
        return (float) Mth.lerp(distance / ramp, factor, 1);
    }

    private void bake() {
        starts = new double[pieces.size()];
        cycle = 0;
        length = 0;
        minFactor = 1;
        spacingFactor = 1;
        for (int i = 0; i < pieces.size(); i++) {
            Piece p = pieces.get(i);
            starts[i] = cycle;
            cycle += p.length() / p.factor();
            length += p.length();
            minFactor = Math.min(minFactor, p.factor());
            spacingFactor = Math.min(spacingFactor, p instanceof Arc ? p.factor() * 2 / Math.PI : p.factor());
        }
        nodeS = new double[nodePieces.length];
        for (int i = 0; i < nodePieces.length; i++) {
            int k = nodePieces[i];
            if (k >= pieces.size()) nodeS[i] = 0;
            else if (nodeArcs[i]) nodeS[i] = starts[k] + pieces.get(k).length() / pieces.get(k).factor() / 2;
            else nodeS[i] = starts[k];
        }
    }

    public double nodeS(int node) {
        return node < nodeS.length ? nodeS[node] : 0;
    }

    public boolean isValid() {
        return !pieces.isEmpty() && cycle > 0;
    }

    public double cycle() {
        return cycle;
    }

    public double length() {
        return length;
    }

    public float minFactor() {
        return minFactor;
    }

    public double spacingFactor() {
        return spacingFactor;
    }

    public List<RopeGeometry.Wrap> wraps() {
        return wraps;
    }

    public double wrapS(double s) {
        if (open) return Mth.clamp(s, 0, cycle);
        return cycle <= 0 ? 0 : ((s % cycle) + cycle) % cycle;
    }

    private int index(double s) {
        int lo = 0, hi = starts.length - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (starts[mid] <= s) lo = mid;
            else hi = mid - 1;
        }
        return lo;
    }

    private double local(int i, double s) {
        Piece p = pieces.get(i);
        double span = p.length() / p.factor();
        return span <= 0 ? 0 : Mth.clamp((s - starts[i]) / span, 0, 1);
    }

    public Vec3 point(double s) {
        if (!isValid()) return Vec3.ZERO;
        s = wrapS(s);
        int i = index(s);
        return pieces.get(i).point(local(i, s));
    }

    public Vec3 tangent(double s) {
        if (!isValid()) return new Vec3(1, 0, 0);
        s = wrapS(s);
        int i = index(s);
        return pieces.get(i).tangent(local(i, s));
    }

    public Vec3 direction(double s) {
        if (!isValid()) return new Vec3(1, 0, 0);
        double window = DIRECTION_WINDOW / Math.max(factorAt(s), 0.05);
        Vec3 chord = point(s + window).subtract(point(s - window));
        return chord.lengthSqr() < 1e-12 ? tangent(s) : chord.normalize();
    }

    private void bakeHeadings() {
        if (!isValid()) return;
        int count = Math.max(64, Mth.ceil(cycle / HEADING_STEP));
        headingStep = cycle / count;
        headings = new Vec3[count];
        int first = 0;
        for (int i = 0; i < pieces.size(); i++)
            if (pieces.get(i) instanceof Line) {
                first = Math.min((int) (starts[i] / headingStep), count - 1);
                break;
            }
        Vec3 previous = null;
        for (int j = 0; j < count; j++) {
            int k = (first + j) % count;
            Vec3 raw = rawHeading(k * headingStep);
            if (raw != null && previous != null && raw.dot(previous) < 0) raw = raw.reverse();
            if (raw != null) previous = raw;
            headings[k] = previous;
        }
        for (int j = 0; j < count && headings[(first + j) % count] == null; j++)
            headings[(first + j) % count] = previous;
    }

    @Nullable
    public Vec3 heading(double s) {
        Vec3 raw = rawHeading(s);
        if (raw == null || headings.length == 0) return raw;
        Vec3 reference = headings[Math.min((int) (wrapS(s) / headingStep), headings.length - 1)];
        return reference != null && raw.dot(reference) < 0 ? raw.reverse() : raw;
    }

    @Nullable
    private Vec3 rawHeading(double s) {
        double scanned = 0;
        double at = s;
        while (scanned <= cycle) {
            double window = HEADING_WINDOW / Math.max(factorAt(at), 0.05);
            Vec3 chord = point(at + window).subtract(point(at - window));
            double horizontal = Math.hypot(chord.x, chord.z);
            if (horizontal > 1e-6 && horizontal >= MIN_HORIZONTAL * chord.length())
                return new Vec3(chord.x / horizontal, 0, chord.z / horizontal);
            at -= window;
            scanned += window;
        }
        return null;
    }

    public float factorAt(double s) {
        if (!isValid()) return 1;
        return pieces.get(index(wrapS(s))).factor();
    }

    public double closest(Vec3 pos, double maxDistance) {
        double best = -1;
        double bestDist = maxDistance * maxDistance;
        for (int i = 0; i < pieces.size(); i++) {
            Piece p = pieces.get(i);
            double span = p.length() / p.factor();
            double t;
            if (p instanceof Line line) {
                Vec3 ab = line.b().subtract(line.a());
                double l2 = ab.lengthSqr();
                t = l2 < 1e-8 ? 0 : Mth.clamp(pos.subtract(line.a()).dot(ab) / l2, 0, 1);
            } else {
                t = 0;
                double d = Double.MAX_VALUE;
                for (int k = 0; k <= 32; k++) {
                    double dk = p.point(k / 32d).distanceToSqr(pos);
                    if (dk < d) {
                        d = dk;
                        t = k / 32d;
                    }
                }
            }
            double dist = p.point(t).distanceToSqr(pos);
            if (dist < bestDist) {
                bestDist = dist;
                best = starts[i] + t * span;
            }
        }
        return best;
    }
}
