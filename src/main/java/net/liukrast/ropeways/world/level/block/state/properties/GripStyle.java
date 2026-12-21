package net.liukrast.ropeways.world.level.block.state.properties;

import net.createmod.catnip.math.VecHelper;
import net.liukrast.blocknet.api.setting.LabeledEnum;
import net.liukrast.ropeways.Ropeways;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public enum GripStyle implements StringRepresentable, LabeledEnum {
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
            Block.box(2, 12, 0, 8, 16, 16),
            Block.box(8, 10, 0, 10, 14, 2),
            Block.box(8, 10, 3, 10, 14, 7),
            Block.box(8, 10, 9, 10, 14, 13),
            Block.box(8, 10, 14, 10, 14, 16))),
    HUGE("huge", 10, 3, 8, Shapes.or(
            Block.box(3, 0, 3, 13, 3, 13),
            Block.box(3, 3, 6, 7, 13, 10),
            Block.box(5, 9, 0, 7, 16, 16),
            Block.box(7, 10, 1, 10, 15, 6),
            Block.box(7, 10, 10, 10, 15, 15)));

    private final String name;
    private final Vec3 valueBox;
    private final VoxelShape shape, flippedShape;

    GripStyle(String name, double boxX, double boxY, double boxZ, VoxelShape shape) {
        this.name = name;
        this.valueBox = VecHelper.voxelSpace(boxX, boxY, boxZ);
        this.shape = shape;
        this.flippedShape = flip(shape);
    }

    public Vec3 valueBox() {
        return valueBox;
    }

    public Vec3 valueBox(boolean flipped) {
        return flipped ? new Vec3(1 - valueBox.x, valueBox.y, 1 - valueBox.z) : valueBox;
    }

    public VoxelShape shape() {
        return shape;
    }

    public VoxelShape shape(boolean flipped) {
        return flipped ? flippedShape : shape;
    }

    private static VoxelShape flip(VoxelShape shape) {
        VoxelShape[] result = {Shapes.empty()};
        shape.forAllBoxes((x1, y1, z1, x2, y2, z2) -> result[0] = Shapes.or(result[0], Shapes.box(1 - x2, y1, 1 - z2, 1 - x1, y2, 1 - z1)));
        return result[0].optimize();
    }

    @Override
    public Component getLabel() {
        return Ropeways.CONSTANTS.translatable("cable_grip.style." + name);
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
