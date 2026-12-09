package net.liukrast.ropeways.world.level.block.state.properties;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import net.liukrast.ropeways.Ropeways;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

public enum CableGripMode implements StringRepresentable, INamedIconOptions {
    CONTRAPTION(AllIcons.I_MOVE_PLACE),
    PHYSICS(AllIcons.I_ROTATE_CCW);

    private final AllIcons icon;

    CableGripMode(AllIcons icon) {
        this.icon = icon;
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
        return Ropeways.CONSTANTS.translationKey("cable_grip.mode." + getSerializedName());
    }
}
