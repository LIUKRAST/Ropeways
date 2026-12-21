package net.liukrast.ropeways.world.level.block.state.properties;

import net.liukrast.blocknet.api.setting.LabeledEnum;
import net.liukrast.ropeways.Ropeways;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

public enum CableSide implements StringRepresentable, LabeledEnum {
    AUTO(null),
    UP(Direction.UP),
    DOWN(Direction.DOWN),
    NORTH(Direction.NORTH),
    SOUTH(Direction.SOUTH),
    EAST(Direction.EAST),
    WEST(Direction.WEST);

    @Nullable public final Direction direction;

    CableSide(@Nullable Direction direction) {
        this.direction = direction;
    }

    public boolean fits(Direction.Axis axis) {
        return direction == null || direction.getAxis() != axis;
    }

    public static List<CableSide> forAxis(Direction.Axis axis) {
        return Arrays.stream(values()).filter(side -> side.fits(axis)).toList();
    }

    public static CableSide byName(String name) {
        for (CableSide side : values())
            if (side.getSerializedName().equals(name)) return side;
        return AUTO;
    }

    @Override
    public @NotNull String getSerializedName() {
        return name().toLowerCase();
    }

    @Override
    public Component getLabel() {
        return Ropeways.CONSTANTS.translatable("bullwheel.cable_side." + getSerializedName());
    }
}
