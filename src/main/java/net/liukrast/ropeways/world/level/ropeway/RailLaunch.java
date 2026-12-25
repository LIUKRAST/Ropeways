package net.liukrast.ropeways.world.level.ropeway;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public record RailLaunch(UUID slot, double cableSpeed, double exitSpeed, double lead, double acceleration, double cruise) {

    public static double holdDistance(double exitSpeed, double lead, double acceleration) {
        return exitSpeed * lead + exitSpeed * exitSpeed / (2 * acceleration);
    }

    @Nullable
    public static RailLaunch plan(UUID slot, double slotDistance, double remaining, double speed,
                                  double cableSpeed, double exitSpeed, double lead, double acceleration) {
        if (cableSpeed <= 1e-6 || exitSpeed <= 1e-6 || remaining <= 0) return null;
        double time = slotDistance / cableSpeed;
        if (speed < acceleration) {
            if (remaining - exitSpeed * lead < 1e-3) lead = remaining / (2 * exitSpeed);
            double fitted = exitSpeed * exitSpeed / (2 * (remaining - exitSpeed * lead));
            return time < lead + exitSpeed / fitted ? null : new RailLaunch(slot, cableSpeed, exitSpeed, lead, fitted, 0);
        }
        double spare = time - lead - exitSpeed / acceleration;
        double rolling = remaining - holdDistance(exitSpeed, lead, acceleration);
        if (spare < 0 || rolling < 0) return null;
        double cruise = acceleration * (Math.sqrt(spare * spare + 2 * rolling / acceleration) - spare);
        if (cruise > exitSpeed || Math.abs(cruise - speed) > 2 * acceleration) return null;
        return new RailLaunch(slot, cableSpeed, exitSpeed, lead, acceleration, cruise);
    }

    public double remaining(double slotDistance) {
        double time = slotDistance / cableSpeed;
        if (time <= lead) return exitSpeed * time;
        double ramp = (exitSpeed - cruise) / acceleration;
        double t = Math.min(time - lead, ramp);
        return exitSpeed * (lead + t) - acceleration * t * t / 2 + cruise * Math.max(0, time - lead - ramp);
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Slot", slot);
        tag.putDouble("CableSpeed", cableSpeed);
        tag.putDouble("ExitSpeed", exitSpeed);
        tag.putDouble("Lead", lead);
        tag.putDouble("Acceleration", acceleration);
        tag.putDouble("Cruise", cruise);
        return tag;
    }

    public static RailLaunch read(CompoundTag tag) {
        return new RailLaunch(tag.getUUID("Slot"), tag.getDouble("CableSpeed"), tag.getDouble("ExitSpeed"), tag.getDouble("Lead"),
                tag.getDouble("Acceleration"), tag.getDouble("Cruise"));
    }
}
