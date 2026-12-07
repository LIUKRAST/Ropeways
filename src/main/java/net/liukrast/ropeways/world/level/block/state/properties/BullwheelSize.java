package net.liukrast.ropeways.world.level.block.state.properties;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import net.liukrast.ropeways.Ropeways;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

public enum BullwheelSize implements StringRepresentable, INamedIconOptions {
    SMALL(AllIcons.I_PRIORITY_VERY_LOW, 2),
    MEDIUM(AllIcons.I_PRIORITY_LOW, 3),
    LARGE(AllIcons.I_PRIORITY_HIGH, 4);

    private static final double CORNER_RATIO = 0.4;

    private final AllIcons icon;
    public final int radius;

    BullwheelSize(AllIcons icon, int radius) {
        this.icon = icon;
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
    public AllIcons getIcon() {
        return icon;
    }

    @Override
    public String getTranslationKey() {
        return Ropeways.CONSTANTS.translationKey("bullwheel.size." + getSerializedName());
    }
}
