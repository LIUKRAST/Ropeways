package net.liukrast.ropeways.world.level.block.state.properties;

import net.liukrast.blocknet.api.setting.LabeledEnum;
import net.liukrast.ropeways.Ropeways;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

public enum BullwheelSize implements StringRepresentable, LabeledEnum {
    SMALL(2),
    MEDIUM(3),
    LARGE(4);

    private static final double CORNER_RATIO = 0.4;

    public final int radius;

    BullwheelSize(int radius) {
        this.radius = radius;
    }

    public int getRadius() {
        return radius;
    }

    public double cornerRadius() {
        return radius * CORNER_RATIO;
    }

    @Override
    public @NotNull String getSerializedName() {
        return name().toLowerCase();
    }

    @Override
    public Component getLabel() {
        return Ropeways.CONSTANTS.translatable("bullwheel.size." + getSerializedName());
    }
}
