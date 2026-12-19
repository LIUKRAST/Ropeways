package net.liukrast.ropeways.world.level.ropeway;

import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public record CableGripPose(Quaternionf arm, Quaternionf jaw) {

    public static CableGripPose of(Vec3 rope, Vec3 heading) {
        Quaternionf yaw = Axis.YP.rotation((float) Math.atan2(heading.x, heading.z));
        float p = -(float) Math.atan2(rope.y, rope.dot(heading));
        final float HALF_PI = (float) (Math.PI / 2.0);
        p = Mth.positiveModulo(p + HALF_PI, (float) Math.PI) - HALF_PI;
        Quaternionf pitch = Axis.XP.rotation(p);
        return new CableGripPose(yaw, new Quaternionf(yaw).mul(pitch));
    }
}
