package net.liukrast.ropeways.world.level.ropeway;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.phys.Vec3;

public record RopeNode(BlockPos pos, Vec3 center, Vec3 axis, double radius, float speedFactor, boolean driver, int sides,
                       double cornerRadius) {

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.put("Pos", NbtUtils.writeBlockPos(pos));
        tag.putDouble("CX", center.x);
        tag.putDouble("CY", center.y);
        tag.putDouble("CZ", center.z);
        tag.putDouble("AX", axis.x);
        tag.putDouble("AY", axis.y);
        tag.putDouble("AZ", axis.z);
        tag.putDouble("Radius", radius);
        tag.putFloat("SpeedFactor", speedFactor);
        tag.putBoolean("Driver", driver);
        tag.putInt("Sides", sides);
        tag.putDouble("CornerRadius", cornerRadius);
        return tag;
    }

    public static RopeNode read(CompoundTag tag) {
        return new RopeNode(
                NbtUtils.readBlockPos(tag, "Pos").orElse(BlockPos.ZERO),
                new Vec3(tag.getDouble("CX"), tag.getDouble("CY"), tag.getDouble("CZ")),
                new Vec3(tag.getDouble("AX"), tag.getDouble("AY"), tag.getDouble("AZ")),
                tag.getDouble("Radius"),
                tag.getFloat("SpeedFactor"),
                tag.getBoolean("Driver"),
                tag.getInt("Sides"),
                tag.getDouble("CornerRadius")
        );
    }
}
