package net.liukrast.ropeways.world.level.ropeway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public record RopeNode(BlockPos pos, Vec3 center, Vec3 axis, double radius, float speedFactor, boolean driver, int sides, double cornerRadius, boolean virtual, @Nullable Direction side, int slack) {
    public static final int MAX_SLACK = 10;

    public RopeNode(BlockPos pos, Vec3 center, Vec3 axis, double radius, float speedFactor, boolean driver, int sides, double cornerRadius, boolean virtual, @Nullable Direction side) {
        this(pos, center, axis, radius, speedFactor, driver, sides, cornerRadius, virtual, side, 0);
    }

    public RopeNode(BlockPos pos, Vec3 center, Vec3 axis, double radius, float speedFactor, boolean driver, int sides, double cornerRadius, boolean virtual) {
        this(pos, center, axis, radius, speedFactor, driver, sides, cornerRadius, virtual, null);
    }

    public RopeNode(BlockPos pos, Vec3 center, Vec3 axis, double radius, float speedFactor, boolean driver, int sides, double cornerRadius) {
        this(pos, center, axis, radius, speedFactor, driver, sides, cornerRadius, false);
    }

    public boolean wheel() {
        return radius > 0 && !virtual;
    }

    public RopeNode withSlack(int slack) {
        return slack == this.slack ? this : new RopeNode(pos, center, axis, radius, speedFactor, driver, sides, cornerRadius, virtual, side, slack);
    }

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
        tag.putBoolean("Virtual", virtual);
        if (side != null) tag.putString("Side", side.getSerializedName());
        if (slack > 0) tag.putInt("Slack", slack);
        return tag;
    }

    public static RopeNode read(CompoundTag tag) {
        BlockPos pos = NbtUtils.readBlockPos(tag, "Pos").orElse(BlockPos.ZERO);
        Vec3 center = new Vec3(tag.getDouble("CX"), tag.getDouble("CY"), tag.getDouble("CZ"));
        boolean virtual = tag.contains("Virtual") ? tag.getBoolean("Virtual") : center.distanceToSqr(Vec3.atCenterOf(pos)) > 1e-8;
        return new RopeNode(
                pos,
                center,
                new Vec3(tag.getDouble("AX"), tag.getDouble("AY"), tag.getDouble("AZ")),
                tag.getDouble("Radius"),
                tag.getFloat("SpeedFactor"),
                tag.getBoolean("Driver"),
                tag.getInt("Sides"),
                tag.getDouble("CornerRadius"),
                virtual,
                tag.contains("Side") ? Direction.byName(tag.getString("Side")) : null,
                Mth.clamp(tag.getInt("Slack"), 0, MAX_SLACK)
        );
    }
}
