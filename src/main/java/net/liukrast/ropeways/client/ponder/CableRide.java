package net.liukrast.ropeways.client.ponder;

import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.liukrast.ropeways.world.level.ropeway.RopeGeometry;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopePath;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

final class CableRide extends TickingInstruction {
    static final double ASSEMBLY_LIFT = 2 / 16d;

    private final ElementLink<WorldSectionElement> grip;
    private final ElementLink<WorldSectionElement> load;
    private final BlockPos driver;
    private final Vec3 clamp;
    private final float rpm;
    @Nullable private final CableRide partner;
    private final List<BlockPos> sheaves = new ArrayList<>();
    private RopePath path;
    private double start;
    private double s;
    private double speed;
    private double shift;
    private double shiftTarget;
    private double shiftRate;
    private double initialHeading;
    private double yaw;
    @Nullable private Vec3 current;

    CableRide(ElementLink<WorldSectionElement> grip, ElementLink<WorldSectionElement> load, BlockPos driver, Vec3 clamp, float rpm, @Nullable CableRide partner) {
        super(false, Integer.MAX_VALUE);
        this.grip = grip;
        this.load = load;
        this.driver = driver;
        this.clamp = clamp;
        this.rpm = rpm;
        this.partner = partner;
    }

    @Nullable
    Vec3 clampPosition() {
        return current;
    }

    private void glide(double amount, double rate) {
        shiftTarget += amount;
        shiftRate = rate;
    }

    private double position() {
        return s + shift;
    }

    @Override
    protected void firstTick(PonderScene scene) {
        super.firstTick(scene);
        current = null;
        RopeChains.invalidate();
        List<RopeNode> nodes = RopewaySavedData.collectLoop(scene.getWorld(), driver);
        path = nodes == null ? null : RopePath.build(nodes);
        sheaves.clear();
        if (nodes != null)
            for (RopeNode node : nodes)
                if (!sheaves.contains(node.pos()) && scene.getWorld().getBlockEntity(node.pos()) instanceof SheaveBlockEntity)
                    sheaves.add(node.pos());
        if (path == null || !path.isValid()) return;
        start = s = Math.max(path.closest(clamp, 2), 0);
        speed = ropeSpeed(nodes);
        Vec3 heading = path.heading(s);
        initialHeading = heading == null ? 0 : RopewayContraptionEntity.headingDegrees(heading);
        yaw = 0;
        shift = shiftTarget = 0;
        if (partner == null || partner.path == null || speed == 0) return;
        double cycle = path.cycle();
        double sign = Math.signum(speed);
        double ahead = sign * (partner.position() - s) / cycle;
        double gap = (ahead - Math.floor(ahead)) * cycle;
        double correction = sign * (cycle / 2 - gap) / 2;
        double rate = Math.abs(speed) / 2;
        partner.glide(correction, rate);
        glide(-correction, rate);
    }

    @Override
    public void tick(PonderScene scene) {
        super.tick(scene);
        if (path == null || !path.isValid()) return;
        s += speed;
        shift += Mth.clamp(shiftTarget - shift, -shiftRate, shiftRate);
        double at = position();
        Vec3 heading = path.heading(at);
        if (heading != null) yaw += Mth.wrapDegrees(RopewayContraptionEntity.headingDegrees(heading) - initialHeading - yaw);
        Vec3 offset = path.point(at).subtract(path.point(start)).add(0, ASSEMBLY_LIFT, 0);
        scene.resolveOptional(grip).ifPresent(e -> place(e, offset, yaw + 180));
        scene.resolveOptional(load).ifPresent(e -> place(e, offset, yaw));
        current = clamp.add(path.point(at).subtract(path.point(start)));
        for (BlockPos pos : sheaves)
            if (scene.getWorld().getBlockEntity(pos) instanceof SheaveBlockEntity sheave) sheave.clampPassing(current);
    }

    private static void place(WorldSectionElement element, Vec3 offset, double yaw) {
        element.setAnimatedOffset(offset, false);
        element.setAnimatedRotation(new Vec3(0, yaw, 0), false);
    }

    private double ropeSpeed(List<RopeNode> nodes) {
        for (int i = 0; i < nodes.size(); i++) {
            RopeNode node = nodes.get(i);
            if (!node.pos().equals(driver)) continue;
            RopeGeometry.Wrap wrap = path.wraps().get(i);
            double winding = node.axis().dot(wrap.radial().cross(wrap.side()));
            double surface = rpm / 1200d * Math.PI * 2 * node.radius();
            return winding < 0 ? -surface : surface;
        }
        return 0;
    }
}
