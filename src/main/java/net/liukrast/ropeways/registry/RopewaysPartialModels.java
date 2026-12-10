package net.liukrast.ropeways.registry;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.liukrast.ropeways.world.level.block.DyedBlock;
import net.liukrast.ropeways.world.level.block.state.properties.GripStyle;
import net.liukrast.ropeways.world.level.block.state.properties.BullwheelSize;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumMap;
import java.util.Map;

public class RopewaysPartialModels {
    public static final PartialModel SHEAVE_HEAD_SMALL = PartialModel.of(Ropeways.CONSTANTS.id("block/sheave_head_small"));
    public static final PartialModel SHEAVE_HEAD_MEDIUM = PartialModel.of(Ropeways.CONSTANTS.id("block/sheave_head_medium"));
    public static final PartialModel SHEAVE_HEAD = PartialModel.of(Ropeways.CONSTANTS.id("block/sheave_head"));
    public static final PartialModel SHEAVE_BASE_SMALL = PartialModel.of(Ropeways.CONSTANTS.id("block/sheave_small"));
    public static final PartialModel SHEAVE_BASE_MEDIUM = PartialModel.of(Ropeways.CONSTANTS.id("block/sheave_medium"));
    public static final PartialModel SHEAVE_BASE = PartialModel.of(Ropeways.CONSTANTS.id("block/sheave"));

    public static final Map<BullwheelSize, Dyed> BULLWHEEL_ROTATING = new EnumMap<>(BullwheelSize.class);

    static {
        for (BullwheelSize size : BullwheelSize.values())
            BULLWHEEL_ROTATING.put(size, new Dyed("bullwheel/" + size.getSerializedName() + "_rotating_%s"));
    }

    public static final PartialModel SNOW_GROOMER_HEAD = PartialModel.of(Ropeways.CONSTANTS.id("block/snow_groomer/head"));

    public static final PartialModel SNOW_CANNON_TURRET_SWIVEL = PartialModel.of(Ropeways.CONSTANTS.id("block/snow_cannon_turret/swivel"));
    public static final PartialModel SNOW_CANNON_TURRET_HEAD = PartialModel.of(Ropeways.CONSTANTS.id("block/snow_cannon_turret/head"));

    public static final Map<GripStyle, Dyed> CABLE_GRIP_ARM = new EnumMap<>(GripStyle.class);
    public static final Map<GripStyle, Dyed> CABLE_GRIP_CLAMP = new EnumMap<>(GripStyle.class);

    static {
        for (GripStyle style : GripStyle.values()) {
            CABLE_GRIP_ARM.put(style, new Dyed("cable_grip/" + style.getSerializedName() + "/%s_arm"));
            CABLE_GRIP_CLAMP.put(style, new Dyed("cable_grip/" + style.getSerializedName() + "/%s_grip"));
        }
    }

    public static PartialModel gripArm(BlockState state) {
        return CABLE_GRIP_ARM.get(style(state)).get(state);
    }

    public static PartialModel gripClamp(BlockState state) {
        return CABLE_GRIP_CLAMP.get(style(state)).get(state);
    }

    private static GripStyle style(BlockState state) {
        return state.hasProperty(CableGripBlock.STYLE) ? state.getValue(CableGripBlock.STYLE) : GripStyle.STANDARD;
    }
    public static final Dyed PISTE_MARKER_PANEL = new Dyed("piste_marker/%s_panel");

    private RopewaysPartialModels() {}

    public static void init() {}

    public static final class Dyed {
        private final Map<DyeColor, PartialModel> models = new EnumMap<>(DyeColor.class);

        private Dyed(String name) {
            for (DyeColor color : DyeColor.values())
                models.put(color, PartialModel.of(Ropeways.CONSTANTS.id("block/" + String.format(name, color.getSerializedName()))));
        }

        public PartialModel get(DyeColor color) {
            return models.get(color);
        }

        public PartialModel get(BlockState state) {
            return state.getBlock() instanceof DyedBlock db ? get(db.getColor()) : null;
        }
    }
}
