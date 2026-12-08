package net.liukrast.ropeways.world.level.ropeway;

import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public record CableGripPose(Quaternionf arm, Quaternionf jaw) {
    private static final double MIN_HORIZONTAL = 0.2;

    public static CableGripPose of(Vec3 rope, Vec3 heading) {
        Quaternionf headingYaw = Axis.YP.rotation((float) Math.atan2(heading.x, heading.z));
        double pitch = Math.atan2(rope.y, rope.dot(heading));
        double flip = Mth.clamp((Math.abs(pitch) - Math.PI / 2) / (Math.PI / 2), 0, 1);
        double roll = Math.signum(pitch) * Math.PI * flip * flip * (3 - 2 * flip);
        Vec3 inPlane = heading.scale(Math.cos(pitch)).add(0, Math.sin(pitch), 0);
        Quaternionf jaw = new Quaternionf().rotationTo(
                        (float) inPlane.x, (float) inPlane.y, (float) inPlane.z,
                        (float) rope.x, (float) rope.y, (float) rope.z)
                .mul(new Quaternionf().rotationAxis((float) pitch, (float) -heading.z, 0, (float) heading.x))
                .mul(new Quaternionf().rotationAxis((float) roll, (float) heading.x, (float) heading.y, (float) heading.z))
                .mul(headingYaw);

        Vec3 flat = new Vec3(rope.x, 0, rope.z);
        if (flat.dot(heading) < 0) flat = flat.reverse();
        double weight = Math.min(flat.length() / MIN_HORIZONTAL, 1);
        Vec3 armDir = weight < 1e-3 ? heading : heading.lerp(flat.normalize(), weight);
        Quaternionf arm = Axis.YP.rotation((float) (Math.atan2(armDir.x, armDir.z) + roll));
        return new CableGripPose(arm, jaw);
    }
}
