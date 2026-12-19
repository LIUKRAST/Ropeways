package net.liukrast.ropeways.client.renderer.blockentity;

import net.liukrast.ropeways.RopewaysClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.client.ClientRopeways;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.liukrast.ropeways.world.level.block.entity.SheaveCurveBehaviour;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.liukrast.ropeways.world.level.ropeway.RopeGeometry;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class RopeRenderer {
    private static final ResourceLocation TEXTURE = Ropeways.CONSTANTS.id("textures/block/cable.png");
    private static final float TEXTURE_WIDTH = 32;

    private RopeRenderer() {}

    public static boolean inRange(BlockEntity be, @Nullable RopeLinkBehaviour link, Vec3 camera) {
        double range = (double) RopewaysClientConfig.cableViewDistance() * RopewaysClientConfig.cableViewDistance();
        Vec3 from = Vec3.atCenterOf(be.getBlockPos());
        if (from.distanceToSqr(camera) < range) return true;
        RopeNode ghostPrev = link == null || be.getLevel() == null ? null : RopeChains.detachedPrev(be.getLevel(), link);
        if (ghostPrev != null && segmentDistanceSqr(camera, ghostPrev.center(), from) < range) return true;
        BlockPos next = link == null ? null : link.getNext();
        if (next == null || be.getLevel() == null) return false;
        for (RopeNode node : SheaveCurveBehaviour.between(be.getLevel(), be.getBlockPos(), next)) {
            if (segmentDistanceSqr(camera, from, node.center()) < range) return true;
            from = node.center();
        }
        return segmentDistanceSqr(camera, from, Vec3.atCenterOf(next)) < range;
    }

    private static double segmentDistanceSqr(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double l2 = ab.lengthSqr();
        double t = l2 < 1e-8 ? 0 : Mth.clamp(p.subtract(a).dot(ab) / l2, 0, 1);
        return a.add(ab.scale(t)).distanceToSqr(p);
    }

    private record Strip(float halfWidth, float u0, float u1) {
        static Strip of(int size) {
            int x = 0;
            for (int s : RopeChains.ROPE_SIZES) {
                if (s == size) break;
                x += s;
            }
            return new Strip(size / 16f / 2, x / TEXTURE_WIDTH, (x + size) / TEXTURE_WIDTH);
        }
    }

    public static void render(Level level, BlockPos origin, RopeLinkBehaviour link, float partialTicks, PoseStack ms, MultiBufferSource buffer) {
        if (link == null) return;
        RopeGeometry.Wrap wrap = RopeChains.wrap(level, link);
        if (wrap == null) return;
        RopeLinkBehaviour nextLink = link(level, link.getNext());
        RopeGeometry.Wrap nextWrap = RopeChains.wrap(level, nextLink);
        RopeGeometry.Wrap ghostNext = nextLink == null ? RopeChains.detachedNextWrap(level, link) : null;
        RopeGeometry.Wrap ghostPrev = RopeChains.detachedPrevWrap(level, link);

        List<Vec3> points = new ArrayList<>();
        List<Vec3> refs = new ArrayList<>();
        Vec3 axis = link.toNode().axis();
        if (drawsArc(level, link, wrap)) points.addAll(wrap.arcSamples());
        else points.add(wrap.out());
        while (refs.size() < points.size()) refs.add(axis);
        if (nextWrap != null) {
            List<RopeGeometry.Wrap> inner = RopeChains.innerWraps(level, link);
            List<RopeNode> innerNodes = RopeChains.between(level, link, nextLink);
            for (int i = 0; i < inner.size(); i++) {
                RopeGeometry.Wrap innerWrap = inner.get(i);
                if (innerWrap.arcLength() > 1e-3) points.addAll(innerWrap.arcSamples());
                else points.add(innerWrap.in());
                while (refs.size() < points.size()) refs.add(innerNodes.get(i).axis());
            }
            points.add(nextWrap.in());
            refs.add(nextLink.toNode().axis());
        } else if (ghostNext != null) {
            points.add(ghostNext.in());
            refs.add(RopeChains.detachedNext(level, link).axis());
        }

        Vec3 before = ghostPrev != null ? unit(wrap.in().subtract(ghostPrev.out())) : entryDirection(level, link, wrap);
        Vec3 after = nextWrap == null ? null : exitDirection(level, nextLink, nextWrap);

        ClientRopeways.ClientCircuit circuit = ClientRopeways.circuitAt(level, origin);
        double travel = circuit != null ? circuit.travelAt(ClientRopeways.renderTime(partialTicks)) : kineticTravel(level, link);
        float scroll = (float) -(travel - Math.floor(travel));

        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        Strip strip = Strip.of(link.getRopeSize());
        Vec3 corner = Vec3.atLowerCornerOf(origin);
        if (points.size() >= 2) tube(level, vc, ms, strip, corner, points, refs, before, after, scroll);
        if (ghostPrev != null) {
            double length = ghostPrev.out().distanceTo(wrap.in());
            float incoming = scroll - (float) (length - Math.floor(length));
            tube(level, vc, ms, strip, corner, List.of(ghostPrev.out(), wrap.in()),
                    List.of(RopeChains.detachedPrev(level, link).axis(), axis), null, before, incoming);
        }
    }

    private static double kineticTravel(Level level, RopeLinkBehaviour link) {
        if (level == Minecraft.getInstance().level || RopeChains.chainStart(level, link) != null) return 0;
        for (RopeLinkBehaviour member : RopeChains.chain(level, link)) {
            if (!(level.getBlockEntity(member.getPos()) instanceof KineticBlockEntity kinetic) || kinetic.getSpeed() == 0) continue;
            RopeGeometry.Wrap wrap = RopeChains.wrap(level, member);
            if (wrap == null) continue;
            RopeNode node = member.toNode();
            double winding = node.axis().dot(wrap.radial().cross(wrap.side()));
            double angle = Math.toRadians(AnimationTickHolder.getRenderTime(level) * kinetic.getSpeed() * 3 / 10.0);
            return angle * node.radius() * (winding < 0 ? -1 : 1);
        }
        return 0;
    }

    @Nullable
    private static RopeLinkBehaviour link(Level level, @Nullable BlockPos pos) {
        return pos == null ? null : RopeLinkBehaviour.get(level, pos);
    }

    private static boolean drawsArc(Level level, RopeLinkBehaviour link, RopeGeometry.Wrap wrap) {
        if (link.getPrev() == null || wrap.arcLength() <= 1e-3) return false;
        return link(level, link.getNext()) != null || RopeChains.detachedNext(level, link) != null;
    }

    @Nullable
    private static Vec3 entryDirection(Level level, RopeLinkBehaviour link, RopeGeometry.Wrap wrap) {
        RopeLinkBehaviour prev = link(level, link.getPrev());
        if (prev == null) return null;
        List<RopeGeometry.Wrap> inner = RopeChains.innerWraps(level, prev);
        RopeGeometry.Wrap prevWrap = inner.isEmpty() ? RopeChains.wrap(level, prev) : inner.getLast();
        return prevWrap == null ? null : unit(wrap.in().subtract(prevWrap.out()));
    }

    @Nullable
    private static Vec3 exitDirection(Level level, RopeLinkBehaviour link, RopeGeometry.Wrap wrap) {
        if (drawsArc(level, link, wrap)) {
            List<Vec3> samples = wrap.arcSamples();
            return unit(samples.get(1).subtract(samples.get(0)));
        }
        List<RopeGeometry.Wrap> inner = RopeChains.innerWraps(level, link);
        RopeGeometry.Wrap nextWrap = inner.isEmpty() ? RopeChains.wrap(level, link(level, link.getNext())) : inner.getFirst();
        return nextWrap == null ? null : unit(nextWrap.in().subtract(wrap.out()));
    }

    @Nullable
    private static Vec3 unit(Vec3 v) {
        double length = v.length();
        return length < 1e-6 ? null : v.scale(1 / length);
    }

    private static void tube(Level level, VertexConsumer vc, PoseStack ms, Strip strip, Vec3 origin, List<Vec3> points,
                             List<Vec3> refs, @Nullable Vec3 before, @Nullable Vec3 after, float vStart) {
        int n = points.size();
        Vec3[] dirs = new Vec3[n - 1];
        for (int i = 0; i < n - 1; i++) dirs[i] = unit(points.get(i + 1).subtract(points.get(i)));

        Vec3[] cuts = new Vec3[n];
        for (int i = 0; i < n; i++) {
            Vec3 in = i > 0 ? dirs[i - 1] : before;
            Vec3 out = i < n - 1 ? dirs[i] : after;
            if (in == null) in = out;
            if (out == null) out = in;
            Vec3 bisector = in == null ? null : unit(in.add(out));
            cuts[i] = bisector != null ? bisector : in;
        }

        float v = vStart;
        for (int i = 0; i < n - 1; i++) {
            Vec3 d = dirs[i];
            if (d == null) continue;
            Vec3 a = points.get(i), b = points.get(i + 1);
            Vec3[] start = section(d, refs.get(i), strip.halfWidth(), null);
            Vec3[] end = section(d, refs.get(i + 1), strip.halfWidth(), start);
            Vec3[] c0 = new Vec3[4], c1 = new Vec3[4];
            for (int k = 0; k < 4; k++) {
                c0[k] = miter(a, start[k], d, cuts[i]).subtract(origin);
                c1[k] = miter(b, end[k], d, cuts[i + 1]).subtract(origin);
            }
            double length = a.distanceTo(b);

            int chunks = Math.max(1, Mth.ceil(length / 4));
            for (int c = 0; c < chunks; c++) {
                double t0 = (double) c / chunks, t1 = (double) (c + 1) / chunks;
                BlockPos lightPos = BlockPos.containing(a.lerp(b, (t0 + t1) / 2));
                int light = level.isLoaded(lightPos) ? LevelRenderer.getLightColor(level, lightPos) : LightTexture.FULL_SKY;
                float v0 = v + (float) (t0 * length), v1 = v + (float) (t1 * length);
                for (int k = 0; k < 4; k++) {
                    int k1 = (k + 1) % 4;
                    Vec3 normal = start[k].add(start[k1]).normalize();
                    quad(vc, ms, strip, c0[k].lerp(c1[k], t0), c0[k1].lerp(c1[k1], t0),
                            c0[k1].lerp(c1[k1], t1), c0[k].lerp(c1[k], t1), normal, v0, v1, light);
                }
            }
            v += (float) length;
        }
    }

    private static Vec3[] section(Vec3 d, Vec3 ref, float halfWidth, @Nullable Vec3[] match) {
        Vec3 side = ref.subtract(d.scale(ref.dot(d)));
        side = side.lengthSqr() < 1e-6 ? RopeGeometry.anyPerpendicular(d) : side.normalize();
        Vec3 up = d.cross(side);
        Vec3[] corners = {
                side.add(up).scale(halfWidth), up.subtract(side).scale(halfWidth),
                side.add(up).scale(-halfWidth), side.subtract(up).scale(halfWidth)
        };
        if (match == null) return corners;
        int best = 0;
        for (int k = 1; k < 4; k++)
            if (corners[k].dot(match[0]) > corners[best].dot(match[0])) best = k;
        Vec3[] rotated = new Vec3[4];
        for (int k = 0; k < 4; k++) rotated[k] = corners[(k + best) % 4];
        return rotated;
    }

    private static Vec3 miter(Vec3 p, Vec3 offset, Vec3 d, Vec3 cut) {
        double dot = d.dot(cut);
        if (Math.abs(dot) < 0.25) dot = Math.copySign(0.25, dot);
        return p.add(offset).add(d.scale(-offset.dot(cut) / dot));
    }

    private static void quad(VertexConsumer vc, PoseStack ms, Strip strip, Vec3 a0, Vec3 b0, Vec3 b1, Vec3 a1,
                             Vec3 n, float v0, float v1, int light) {
        vertex(vc, ms, a0, strip.u0(), v0, n, light);
        vertex(vc, ms, b0, strip.u1(), v0, n, light);
        vertex(vc, ms, b1, strip.u1(), v1, n, light);
        vertex(vc, ms, a1, strip.u0(), v1, n, light);
    }

    private static void vertex(VertexConsumer vc, PoseStack ms, Vec3 p, float u, float v, Vec3 n, int light) {
        PoseStack.Pose pose = ms.last();
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }
}
