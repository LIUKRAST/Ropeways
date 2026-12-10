package net.liukrast.ropeways.world.level.block.state.properties;

import net.createmod.catnip.math.VecHelper;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public enum GripStyle implements StringRepresentable {
    STANDARD("standard", 6.5, 2, 8, Shapes.or(
            Block.box(3, 0, 5, 10, 2, 11),
            Block.box(1, 0, 6, 3, 9, 10),
            Block.box(4, 7, 4, 6, 10, 12),
            Block.box(3, 8, 5, 7, 11, 11),
            Block.box(1, 10, 5, 9, 12, 11),
            Block.box(0, 12, 3, 4, 16, 13))),
    LARGE("large", 10, 3, 8, Shapes.or(
            Block.box(3, 0, 3, 13, 3, 13),
            Block.box(3, 3, 6, 7, 14, 10),
            Block.box(1, 14, 0, 7, 16, 16),
            Block.box(7, 12, 0, 9, 16, 2),
            Block.box(7, 12, 3, 9, 16, 7),
            Block.box(7, 12, 9, 9, 16, 13),
            Block.box(7, 12, 14, 9, 16, 16)));

    private final String name;
    private final Vec3 valueBox;
    private final VoxelShape shape;

    GripStyle(String name, double boxX, double boxY, double boxZ, VoxelShape shape) {
        this.name = name;
        this.valueBox = VecHelper.voxelSpace(boxX, boxY, boxZ);
        this.shape = shape;
    }

    public Vec3 valueBox() {
        return valueBox;
    }

    public VoxelShape shape() {
        return shape;
    }

    public GripStyle next() {
        GripStyle[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    @Override
    public @NotNull String getSerializedName() {
        return name;
    }
}
