package net.liukrast.ropeways.world.level.block.state.properties;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import net.liukrast.ropeways.Ropeways;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum ControlsMode implements StringRepresentable, INamedIconOptions {
    BUTTON(AllIcons.I_PLAY),
    LEVER(AllIcons.I_PAUSE);

    private final AllIcons icon;

    ControlsMode(AllIcons icon) {
        this.icon = icon;
    }

    public static ControlsMode of(@Nullable CompoundTag blockEntityData) {
        return blockEntityData != null && blockEntityData.getInt("ScrollValue") == LEVER.ordinal() ? LEVER : BUTTON;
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
        return Ropeways.CONSTANTS.translationKey("cable_car_controls.mode." + getSerializedName());
    }
}
