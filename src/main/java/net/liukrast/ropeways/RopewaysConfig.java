package net.liukrast.ropeways;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class RopewaysConfig {
    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.DoubleValue MAX_SWING_ANGLE;
    private static final ModConfigSpec.DoubleValue SWING_DAMPING;
    private static final ModConfigSpec.DoubleValue SWING_STIFFNESS;
    private static final ModConfigSpec.DoubleValue GRIP_REACH;
    private static final ModConfigSpec.BooleanValue SEAT_AUTO_RELEASE;
    private static final ModConfigSpec.DoubleValue CARRIER_SPACING;
    private static final ModConfigSpec.DoubleValue MAX_SLIP;
    private static final ModConfigSpec.DoubleValue SPEED_TOLERANCE;
    private static final ModConfigSpec.DoubleValue DOUBLE_CABLE_MISMATCH;
    private static final ModConfigSpec.DoubleValue MAX_CABLE_SPAN;
    private static final ModConfigSpec.DoubleValue BLOCKS_PER_CABLE;
    private static final ModConfigSpec.IntValue MAX_WHEELS;
    private static final ModConfigSpec.IntValue SYNC_INTERVAL;
    private static final ModConfigSpec.IntValue MIN_STATION_SPEED;
    private static final ModConfigSpec.IntValue MAX_STATION_SPEED;
    private static final ModConfigSpec.IntValue DEFAULT_STATION_SPEED;
    private static final ModConfigSpec.DoubleValue STATION_RAMP;
    private static final ModConfigSpec.DoubleValue MAX_CURVE_LENGTH;
    private static final ModConfigSpec.DoubleValue MAX_CURVE_DEFLECTION;
    private static final ModConfigSpec.DoubleValue MAX_CURVE_GRADE;
    private static final ModConfigSpec.IntValue CURVES_PER_SHEAVE;
    private static final ModConfigSpec.DoubleValue MAX_SUPPORT_LENGTH;
    private static final ModConfigSpec.IntValue SUPPORTS_PER_SHEAVE;
    private static final ModConfigSpec.IntValue CONTROLS_PULSE;
    private static final ModConfigSpec.DoubleValue SNOW_CANNON_RANGE;
    private static final ModConfigSpec.IntValue SNOW_CANNON_WATER_PER_SHOT;
    private static final ModConfigSpec.IntValue SNOW_CANNON_TANK;
    private static final ModConfigSpec.DoubleValue SNOW_MELTING_TEMPERATURE;
    private static final ModConfigSpec.DoubleValue BULLWHEEL_STRESS;
    private static final ModConfigSpec.DoubleValue SNOW_CANNON_STRESS;
    private static final ModConfigSpec.DoubleValue SNOW_CANNON_TURRET_STRESS;

    private static final ModConfigSpec.DoubleValue MAX_RAIL_SPAN;
    private static final ModConfigSpec.IntValue MAX_RAIL_WHEELS;
    private static final ModConfigSpec.DoubleValue TRANSFER_ACCELERATION;
    private static final ModConfigSpec.DoubleValue TRANSFER_WHEEL_STRESS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.translation(key("carriers")).push("carriers");
        MAX_SWING_ANGLE = builder
                .comment("Physics contraptions swing on their Cable Grips when the cable speeds up, slows down, stops or turns. Maximum swing angle in degrees, 0 keeps them rigid")
                .translation(key("max_swing_angle"))
                .defineInRange("maxSwingAngle", 25.0, 0, 60);
        SWING_DAMPING = builder
                .comment("How quickly the swinging of physics contraptions fades out, as a fraction of critical damping: 0 never stops, 1 settles without swinging back")
                .translation(key("swing_damping"))
                .defineInRange("swingDampingRatio", 0.6, 0, 4);
        SWING_STIFFNESS = builder
                .comment("How strongly physics contraptions are pulled back upright, on top of gravity. 0 leaves only gravity, so a lopsided contraption hangs tilted")
                .translation(key("swing_stiffness"))
                .defineInRange("swingStiffness", 8.0, 0, 200);
        GRIP_REACH = builder
                .comment("How far from its clamp, in blocks, a Cable Grip looks for a cable when assembling")
                .translation(key("grip_reach"))
                .defineInRange("gripReach", 1.25, 0.5, 4);
        SEAT_AUTO_RELEASE = builder
                .comment("Players on an Iron Seat get off on their own when the contraption reaches the next station")
                .translation(key("seat_auto_release"))
                .define("seatAutoRelease", true);
        CARRIER_SPACING = builder
                .comment("Minimum free space, in blocks, kept between two contraptions on the same cable")
                .translation(key("carrier_spacing"))
                .defineInRange("carrierSpacing", 1.0, 0, 16);
        MAX_SLIP = builder
                .comment("When contraptions are added or removed, the others glide to even spacing. Fastest glide, as a fraction of the cable speed")
                .translation(key("max_slip"))
                .defineInRange("maxSlip", 0.25, 0.01, 1);
        SPEED_TOLERANCE = builder
                .comment("Two driving Bullwheels whose cable speeds differ by more than this fraction jam the circuit")
                .translation(key("speed_tolerance"))
                .defineInRange("speedTolerance", 0.01, 0, 1);
        DOUBLE_CABLE_MISMATCH = builder
                .comment("Largest difference in length, as a fraction, between the two cables of a double-cable contraption")
                .translation(key("double_cable_mismatch"))
                .defineInRange("doubleCableMismatch", 0.02, 0, 0.5);
        builder.pop();

        builder.translation(key("cables")).push("cables");
        MAX_CABLE_SPAN = builder
                .comment("Longest span, in blocks, between two wheels that a player can connect with a Cable")
                .translation(key("max_cable_span"))
                .defineInRange("maxCableSpan", 300.0, 8, 1024);
        BLOCKS_PER_CABLE = builder
                .comment("Blocks of span laid with one Cable item")
                .translation(key("blocks_per_cable"))
                .defineInRange("blocksPerCable", 2.0, 0.25, 64);
        MAX_WHEELS = builder
                .comment("Most wheels, virtual sheaves included, in one cable circuit")
                .translation(key("max_wheels"))
                .defineInRange("maxWheels", 512, 16, 8192);
        SYNC_INTERVAL = builder
                .comment("Ticks between two full synchronisations of a moving circuit with the clients")
                .translation(key("sync_interval"))
                .defineInRange("syncInterval", 20, 1, 200);
        builder.pop();

        builder.translation(key("stations")).push("stations");
        MIN_STATION_SPEED = builder
                .comment("Lowest station speed a Bullwheel can be set to, in percent of the cable speed")
                .translation(key("min_station_speed"))
                .defineInRange("minStationSpeed", 10, 1, 100);
        MAX_STATION_SPEED = builder
                .comment("Highest station speed a Bullwheel can be set to, in percent of the cable speed")
                .translation(key("max_station_speed"))
                .defineInRange("maxStationSpeed", 100, 1, 100);
        DEFAULT_STATION_SPEED = builder
                .comment("Station speed of a newly placed Bullwheel, in percent of the cable speed")
                .translation(key("default_station_speed"))
                .defineInRange("defaultStationSpeed", 30, 1, 100);
        STATION_RAMP = builder
                .comment("Length, in blocks, over which contraptions slow down before a station and speed up after it. Existing circuits pick it up after a restart")
                .translation(key("station_ramp"))
                .defineInRange("stationRamp", 6.0, 0.5, 64);
        builder.pop();

        builder.translation(key("rails")).push("rails");
        MAX_RAIL_SPAN = builder
                .comment("Longest Transfer Rail between two wheels or switches, in blocks")
                .translation(key("max_rail_span"))
                .defineInRange("maxRailSpan", 24.0, 2, 64);
        MAX_RAIL_WHEELS = builder
                .comment("Most Transfer Wheels on one rail")
                .translation(key("max_rail_wheels"))
                .defineInRange("maxRailWheels", 32, 1, 128);
        TRANSFER_ACCELERATION = builder
                .comment("How fast cable cars speed up and slow down on a Transfer Rail, in blocks per tick, per tick")
                .translation(key("transfer_acceleration"))
                .defineInRange("acceleration", 0.005, 0.0005, 0.1);
        builder.pop();

        builder.translation(key("curves")).push("curves");
        MAX_CURVE_LENGTH = builder
                .comment("Longest sheave curve, in blocks")
                .translation(key("max_curve_length"))
                .defineInRange("maxCurveLength", 64.0, 4, 256);
        MAX_CURVE_DEFLECTION = builder
                .comment("Largest turn, in degrees, taken by one sheave of a curve")
                .translation(key("max_curve_deflection"))
                .defineInRange("maxCurveDeflection", 45.0, 5, 90);
        MAX_CURVE_GRADE = builder
                .comment("Steepest slope of a sheave curve, height over horizontal distance")
                .translation(key("max_curve_grade"))
                .defineInRange("maxCurveGrade", 1.0, 0.1, 4);
        CURVES_PER_SHEAVE = builder
                .comment("Most curves a single sheave can be part of")
                .translation(key("curves_per_sheave"))
                .defineInRange("curvesPerSheave", 2, 1, 2);
        builder.pop();

        builder.translation(key("supports")).push("supports");
        MAX_SUPPORT_LENGTH = builder
                .comment("Longest girder arm from a sheave to its support block, in blocks")
                .translation(key("max_support_length"))
                .defineInRange("maxSupportLength", 8.0, 1, 32);
        SUPPORTS_PER_SHEAVE = builder
                .comment("Most girder arms a single sheave can have")
                .translation(key("supports_per_sheave"))
                .defineInRange("supportsPerSheave", 2, 1, 4);
        builder.pop();

        builder.translation(key("controls")).push("controls");
        CONTROLS_PULSE = builder
                .comment("Ticks a Cable Car Controls button stays pressed")
                .translation(key("controls_pulse"))
                .defineInRange("pulseTicks", 40, 2, 1200);
        builder.pop();

        builder.translation(key("snow")).push("snow");
        SNOW_CANNON_RANGE = builder
                .comment("Range, in blocks, of a Snow Cannon at full speed")
                .translation(key("snow_cannon_range"))
                .defineInRange("snowCannonRange", 48.0, 4, 256);
        SNOW_CANNON_WATER_PER_SHOT = builder
                .comment("Water, in mB, used by one Snow Cannon shot")
                .translation(key("snow_cannon_water_per_shot"))
                .defineInRange("snowCannonWaterPerShot", 10, 0, 1000);
        SNOW_CANNON_TANK = builder
                .comment("Water tank capacity of a Snow Cannon, in mB")
                .translation(key("snow_cannon_tank"))
                .defineInRange("snowCannonTank", 1000, 100, 64000);
        SNOW_MELTING_TEMPERATURE = builder
                .comment("Snow made by Snow Cannons melts in biomes warmer than this base temperature")
                .translation(key("snow_melting_temperature"))
                .defineInRange("meltingTemperature", 1.0, -2, 4);
        builder.pop();

        builder.translation(key("stress")).push("stress");
        BULLWHEEL_STRESS = builder
                .comment("Stress impact of a Bullwheel driving a cable, per RPM")
                .translation(key("bullwheel_stress"))
                .defineInRange("bullwheel", 8.0, 0, 1024);
        SNOW_CANNON_STRESS = builder
                .comment("Stress impact of a Snow Cannon, per RPM")
                .translation(key("snow_cannon_stress"))
                .defineInRange("snowCannon", 4.0, 0, 1024);
        SNOW_CANNON_TURRET_STRESS = builder
                .comment("Stress impact of a Snow Cannon Turret, per RPM")
                .translation(key("snow_cannon_turret_stress"))
                .defineInRange("snowCannonTurret", 4.0, 0, 1024);
        TRANSFER_WHEEL_STRESS = builder
                .comment("Stress impact of a Transfer Wheel, per RPM")
                .translation(key("transfer_wheel_stress"))
                .defineInRange("transferWheel", 1.0, 0, 1024);
        builder.pop();

        SPEC = builder.build();
    }

    private RopewaysConfig() {}

    private static String key(String name) {
        return Ropeways.CONSTANTS.getModId() + ".configuration." + name;
    }

    private static <T> T get(ModConfigSpec.ConfigValue<T> value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public static double maxSwingAngle() {
        return get(MAX_SWING_ANGLE);
    }

    public static double swingDamping() {
        return get(SWING_DAMPING);
    }

    public static double swingStiffness() {
        return get(SWING_STIFFNESS);
    }

    public static double gripReach() {
        return get(GRIP_REACH);
    }

    public static boolean seatAutoRelease() {
        return get(SEAT_AUTO_RELEASE);
    }

    public static double carrierSpacing() {
        return get(CARRIER_SPACING);
    }

    public static double maxSlip() {
        return get(MAX_SLIP);
    }

    public static double speedTolerance() {
        return get(SPEED_TOLERANCE);
    }

    public static double doubleCableMismatch() {
        return get(DOUBLE_CABLE_MISMATCH);
    }

    public static double maxCableSpan() {
        return get(MAX_CABLE_SPAN);
    }

    public static double blocksPerCable() {
        return get(BLOCKS_PER_CABLE);
    }

    public static int maxWheels() {
        return get(MAX_WHEELS);
    }

    public static int syncInterval() {
        return get(SYNC_INTERVAL);
    }

    public static int minStationSpeed() {
        return Math.min(get(MIN_STATION_SPEED), get(MAX_STATION_SPEED));
    }

    public static int maxStationSpeed() {
        return Math.max(get(MIN_STATION_SPEED), get(MAX_STATION_SPEED));
    }

    public static int defaultStationSpeed() {
        return Math.clamp(get(DEFAULT_STATION_SPEED), minStationSpeed(), maxStationSpeed());
    }

    public static double stationRamp() {
        return get(STATION_RAMP);
    }

    public static double maxCurveLength() {
        return get(MAX_CURVE_LENGTH);
    }

    public static double maxCurveDeflection() {
        return Math.toRadians(get(MAX_CURVE_DEFLECTION));
    }

    public static double maxCurveGrade() {
        return get(MAX_CURVE_GRADE);
    }

    public static int curvesPerSheave() {
        return get(CURVES_PER_SHEAVE);
    }

    public static double maxSupportLength() {
        return get(MAX_SUPPORT_LENGTH);
    }

    public static int supportsPerSheave() {
        return get(SUPPORTS_PER_SHEAVE);
    }

    public static int controlsPulse() {
        return get(CONTROLS_PULSE);
    }

    public static double snowCannonRange() {
        return get(SNOW_CANNON_RANGE);
    }

    public static int snowCannonWaterPerShot() {
        return get(SNOW_CANNON_WATER_PER_SHOT);
    }

    public static int snowCannonTank() {
        return get(SNOW_CANNON_TANK);
    }

    public static double meltingTemperature() {
        return get(SNOW_MELTING_TEMPERATURE);
    }

    public static double bullwheelStress() {
        return get(BULLWHEEL_STRESS);
    }

    public static double snowCannonStress() {
        return get(SNOW_CANNON_STRESS);
    }

    public static double snowCannonTurretStress() {
        return get(SNOW_CANNON_TURRET_STRESS);
    }

    public static double maxRailSpan() {
        return get(MAX_RAIL_SPAN);
    }

    public static int maxRailWheels() {
        return get(MAX_RAIL_WHEELS);
    }

    public static double transferAcceleration() {
        return get(TRANSFER_ACCELERATION);
    }

    public static double transferWheelStress() {
        return get(TRANSFER_WHEEL_STRESS);
    }
}
