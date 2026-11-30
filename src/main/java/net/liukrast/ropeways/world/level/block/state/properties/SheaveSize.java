package net.liukrast.ropeways.world.level.block.state.properties;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import net.liukrast.ropeways.Ropeways;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

public enum SheaveSize implements StringRepresentable, INamedIconOptions {
    SMALL(AllIcons.I_PRIORITY_VERY_LOW, new AABB(5, 2, 10, 11, 14, 16), new AABB(4, 4, 6, 12, 12, 10)),
    MEDIUM(AllIcons.I_PRIORITY_LOW, new AABB(3, 1, 10, 13, 15, 16), new AABB(3, 3, 6, 13, 13, 10)),
    LARGE(AllIcons.I_PRIORITY_HIGH, new AABB(0, 0, 10, 16, 16, 16), new AABB(1, 1, 4, 15, 15, 10));

    private final AllIcons icon;
    public final AABB base;
    public final AABB head;

    SheaveSize(AllIcons icon, AABB base, AABB head) {
        this.icon = icon;
        this.base = base;
        this.head = head;
    }

    public double ropeRadius() {
        return (head.getXsize() / 2 + 1) / 16d;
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
        return Ropeways.CONSTANTS.translationKey("sheave.size." + getSerializedName());
    }
}
