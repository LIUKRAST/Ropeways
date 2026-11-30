package net.liukrast.ropeways.registry;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.liukrast.ropeways.Ropeways;

public class RopewaysPartialModels {
    public static final PartialModel SHEAVE_HEAD_SMALL = PartialModel.of(Ropeways.CONSTANTS.id("block/sheave_head_small"));
    public static final PartialModel SHEAVE_HEAD_MEDIUM = PartialModel.of(Ropeways.CONSTANTS.id("block/sheave_head_medium"));
    public static final PartialModel SHEAVE_HEAD = PartialModel.of(Ropeways.CONSTANTS.id("block/sheave_head"));

    public static final PartialModel BULLWHEEL_OCTAGON = PartialModel.of(Ropeways.CONSTANTS.id("block/bullwheel_octagon"));

    public static final PartialModel ROPE_GRIP_ARM = PartialModel.of(Ropeways.CONSTANTS.id("block/rope_grip_arm"));
    public static final PartialModel ROPE_GRIP_JAW = PartialModel.of(Ropeways.CONSTANTS.id("block/rope_grip_jaw"));
    public static final PartialModel BULLWHEEL_AXIS = PartialModel.of(Ropeways.CONSTANTS.id("block/bullwheel_axis"));

    private RopewaysPartialModels() {}

    public static void init() {}
}
