package net.liukrast.ropeways;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class RopewaysClientConfig {
    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.IntValue CABLE_VIEW_DISTANCE;
    private static final ModConfigSpec.DoubleValue SHEAVE_WOBBLE_RANGE;
    private static final ModConfigSpec.DoubleValue SHEAVE_WOBBLE_DECAY;
    private static final ModConfigSpec.IntValue SNOW_PARTICLES;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.translation(key("rendering")).push("rendering");
        CABLE_VIEW_DISTANCE = builder
                .comment("Cables are drawn while the camera is within this many blocks of them. Chunks at both ends of a span must still be loaded")
                .translation(key("cable_view_distance"))
                .defineInRange("cableViewDistance", 128, 32, 1024);
        SHEAVE_WOBBLE_RANGE = builder
                .comment("Distance, in blocks, at which a passing Cable Grip makes a sheave wobble, 0 turns the wobble off")
                .translation(key("sheave_wobble_range"))
                .defineInRange("sheaveWobbleRange", 1.0, 0, 4);
        SHEAVE_WOBBLE_DECAY = builder
                .comment("How much of the wobble is left after each tick, lower values settle faster")
                .translation(key("sheave_wobble_decay"))
                .defineInRange("sheaveWobbleDecay", 0.9, 0, 0.99);
        SNOW_PARTICLES = builder
                .comment("Snow particles spawned by each working Snow Cannon per tick")
                .translation(key("snow_particles"))
                .defineInRange("snowParticles", 3, 0, 16);
        builder.pop();

        SPEC = builder.build();
    }

    private RopewaysClientConfig() {}

    private static String key(String name) {
        return Ropeways.CONSTANTS.getModId() + ".configuration." + name;
    }

    private static <T> T get(ModConfigSpec.ConfigValue<T> value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public static int cableViewDistance() {
        return get(CABLE_VIEW_DISTANCE);
    }

    public static double sheaveWobbleRange() {
        return get(SHEAVE_WOBBLE_RANGE);
    }

    public static float sheaveWobbleDecay() {
        return get(SHEAVE_WOBBLE_DECAY).floatValue();
    }

    public static int snowParticles() {
        return get(SNOW_PARTICLES);
    }
}
