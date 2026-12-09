package net.liukrast.ropeways.world.level.block.state.properties;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public enum SheaveFacing implements StringRepresentable {
    NORTH(0, 0, -1),
    NORTH_EAST(1, 0, -1),
    EAST(1, 0, 0),
    SOUTH_EAST(1, 0, 1),
    SOUTH(0, 0, 1),
    SOUTH_WEST(-1, 0, 1),
    WEST(-1, 0, 0),
    NORTH_WEST(-1, 0, -1),
    UP(0, 1, 0),
    DOWN(0, -1, 0);

    private static final SheaveFacing[] HORIZONTAL = {NORTH, NORTH_EAST, EAST, SOUTH_EAST, SOUTH, SOUTH_WEST, WEST, NORTH_WEST};

    private final int x, y, z;
    private final Vec3 vector;

    SheaveFacing(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.vector = new Vec3(x, y, z).normalize();
    }

    public Vec3 vector() {
        return vector;
    }

    public boolean isVertical() {
        return y != 0;
    }

    public boolean isDiagonal() {
        return x != 0 && z != 0;
    }

    public float yRot() {
        return (float) Math.toDegrees(Math.atan2(-vector.x, vector.z));
    }

    public static SheaveFacing of(Direction direction) {
        return switch (direction) {
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            case UP -> UP;
            case DOWN -> DOWN;
        };
    }

    public static SheaveFacing horizontal(float degreesClockwiseFromNorth) {
        return HORIZONTAL[Math.floorMod(Math.round(degreesClockwiseFromNorth / 45f), HORIZONTAL.length)];
    }

    public static SheaveFacing nearestHorizontal(Vec3 axis) {
        SheaveFacing best = NORTH;
        for (SheaveFacing facing : HORIZONTAL)
            if (facing.vector.dot(axis) > best.vector.dot(axis)) best = facing;
        return best;
    }

    private static SheaveFacing of(int x, int y, int z) {
        for (SheaveFacing facing : values())
            if (facing.x == x && facing.y == y && facing.z == z) return facing;
        return NORTH;
    }

    public SheaveFacing rotate(Rotation rotation) {
        if (isVertical()) return this;
        int index = ordinal();
        int steps = switch (rotation) {
            case NONE -> 0;
            case CLOCKWISE_90 -> 2;
            case CLOCKWISE_180 -> 4;
            case COUNTERCLOCKWISE_90 -> 6;
        };
        return HORIZONTAL[Mth.positiveModulo(index + steps, HORIZONTAL.length)];
    }

    public SheaveFacing mirror(Mirror mirror) {
        return switch (mirror) {
            case NONE -> this;
            case LEFT_RIGHT -> of(x, y, -z);
            case FRONT_BACK -> of(-x, y, z);
        };
    }

    @Override
    public @NotNull String getSerializedName() {
        return name().toLowerCase();
    }
}
