package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import net.liukrast.ropeways.Ropeways;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

public enum BullwheelSize implements StringRepresentable, INamedIconOptions {
    SMALL(AllIcons.I_PRIORITY_VERY_LOW, 2.5),
    MEDIUM(AllIcons.I_PRIORITY_LOW, 3.5),
    LARGE(AllIcons.I_PRIORITY_HIGH, 4.5);

    public static final double MODEL_RADIUS = 2.5;

    private final AllIcons icon;
    public final double radius;

    BullwheelSize(AllIcons icon, double radius) {
        this.icon = icon;
        this.radius = radius;
    }

    public float modelScale() {
        return (float) (radius / MODEL_RADIUS);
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
