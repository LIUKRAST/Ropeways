package net.liukrast.ropeways.world.level.block.entity;

import net.liukrast.ropeways.RopewaysClientConfig;
import net.liukrast.ropeways.Ropeways;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.google.common.collect.ImmutableList;
import net.liukrast.ropeways.world.level.ropeway.SheaveSupportHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.item.SheaveItem;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveFacing;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveSize;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurve;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.liukrast.ropeways.world.level.structure.PositionMapper;
import net.liukrast.ropeways.world.level.structure.StructurePositions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SheaveBlockEntity extends SmartBlockEntity implements StructurePositions {
    public static final double MAX_OFFSET = 0.5;
    public static final int MAX_YAW_ADJUST = 22;
    public static final int MAX_OFFSET_PIXELS = 8;

    public RopeLinkBehaviour link;
    public SheaveCurveBehaviour curves;
    public SheaveSupportBehaviour supports;
    public ScrollOptionBehaviour<SheaveSize> size;
    public ScrollValueBehaviour yawAdjust;
    public ScrollValueBehaviour offsetAdjust;
    private SheaveSize lastAcceptedSize = SheaveSize.SMALL;
    private static List<Vec3> floatingLast = List.of();
    private static List<Vec3> floatingNext = new ArrayList<>();
    private static long floatingTime = Long.MIN_VALUE;

    private float wobble;
    private float prevWobble;
    private final List<Vec3> passingClamps = new ArrayList<>();
    private final Map<BlockPos, float[][]> virtualWobble = new HashMap<>();
    private float yaw = Float.NaN;
    private Vec3 offset = Vec3.ZERO;

    public SheaveBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.SHEAVE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(link = new RopeLinkBehaviour(this, this::toNode));
        behaviours.add(curves = new SheaveCurveBehaviour(this));
        behaviours.add(supports = new SheaveSupportBehaviour(this));
        size = new ScrollOptionBehaviour<>(SheaveSize.class, Ropeways.CONSTANTS.translatable("sheave.size"), this, new HeadValueBox()) {
            @Override
            public boolean bypassesInput(ItemStack mainhandItem) {
                return super.bypassesInput(mainhandItem) || bypasses(mainhandItem);
            }
        };
        size.value = getBlockState().getValue(SheaveBlock.SIZE).ordinal();
        size.withCallback(this::onSizeChanged);
        behaviours.add(size);
        behaviours.add(yawAdjust = new AdjustBehaviour(AdjustBehaviour.YAW, "sheave.yaw", this, new SideValueBox(false), MAX_YAW_ADJUST, "°"));
        yawAdjust.withCallback(this::onYawAdjusted);
        behaviours.add(offsetAdjust = new AdjustBehaviour(AdjustBehaviour.OFFSET, "sheave.offset", this, new SideValueBox(true), MAX_OFFSET_PIXELS, " px"));
        offsetAdjust.withCallback(this::onOffsetAdjusted);
    }

    private static boolean bypasses(ItemStack stack) {
        return RopeConnectionHandler.isCableItem(stack) || stack.getItem() instanceof SheaveItem || SheaveSupportHandler.isGirder(stack);
    }

    private boolean adjustable() {
        return !getBlockState().getValue(SheaveBlock.FACING).isVertical();
    }

    private int yawAdjustment() {
        if (!hasYaw() || !adjustable()) return 0;
        return Math.round(Mth.wrapDegrees(yaw - getBlockState().getValue(SheaveBlock.FACING).yRot()));
    }

    private int offsetAdjustment() {
        return (int) Math.round(offset.dot(axis()) * 16);
    }

    private void syncAdjusters() {
        if (offset == null) return;
        if (yawAdjust != null) yawAdjust.value = Mth.clamp(yawAdjustment(), -MAX_YAW_ADJUST, MAX_YAW_ADJUST);
        if (offsetAdjust != null) offsetAdjust.value = Mth.clamp(offsetAdjustment(), -MAX_OFFSET_PIXELS, MAX_OFFSET_PIXELS);
    }

    private void onYawAdjusted(int value) {
        if (!adjustable()) return;
        float base = getBlockState().getValue(SheaveBlock.FACING).yRot();
        Vec3 along = axis().scale(offset.dot(axis()));
        Vec3 across = offset.subtract(along);
        float next = value == 0 ? Float.NaN : Mth.wrapDegrees(base + value);
        applyPlacement(next, across.add(axisOf(Float.isNaN(next) ? base : next).scale(offset.dot(axis()))));
    }

    private void onOffsetAdjusted(int value) {
        Vec3 axis = axis();
        Vec3 across = offset.subtract(axis.scale(offset.dot(axis)));
        applyPlacement(yaw, across.add(axis.scale(value / 16d)));
    }

    private void applyPlacement(float nextYaw, Vec3 nextOffset) {
        if (!(level instanceof ServerLevel server)) return;
        float oldYaw = yaw;
        Vec3 oldOffset = offset;
        yaw = nextYaw;
        offset = clampOffset(nextOffset);
        syncState();
        if (!RopewaySavedData.get(server).refreshNode(server, worldPosition)) {
            yaw = oldYaw;
            offset = oldOffset;
            syncState();
        } else SheaveCurveBehaviour.refresh(server, worldPosition);
        syncAdjusters();
        RopeSync.update(this);
    }

    private static Vec3 clampOffset(Vec3 offset) {
        return new Vec3(Mth.clamp(offset.x, -MAX_OFFSET, MAX_OFFSET), Mth.clamp(offset.y, -MAX_OFFSET, MAX_OFFSET), Mth.clamp(offset.z, -MAX_OFFSET, MAX_OFFSET));
    }

    @Override
    public void initialize() {
        super.initialize();
        lastAcceptedSize = getBlockState().getValue(SheaveBlock.SIZE);
        if (level instanceof ServerLevel) syncState();
    }

    private void syncState() {
        assert level != null;
        BlockState state = getBlockState();
        BlockState target = state.setValue(SheaveBlock.FREE, isFree());
        SheaveFacing facing = state.getValue(SheaveBlock.FACING);
        if (hasYaw() && !facing.isVertical()) target = target.setValue(SheaveBlock.FACING, SheaveFacing.nearestHorizontal(axis()));
        if (target != state) level.setBlock(worldPosition, target, 3);
    }

    public boolean hasYaw() {
        return !Float.isNaN(yaw);
    }

    public boolean isFree() {
        return hasYaw() || offset.lengthSqr() > 1e-8;
    }

    public Vec3 getOffset() {
        return offset;
    }

    public Vec3 center() {
        return Vec3.atCenterOf(worldPosition).add(offset);
    }

    public float yawDegrees() {
        SheaveFacing facing = getBlockState().getValue(SheaveBlock.FACING);
        return hasYaw() && !facing.isVertical() ? yaw : facing.yRot();
    }

    public Vec3 axis() {
        SheaveFacing facing = getBlockState().getValue(SheaveBlock.FACING);
        if (!hasYaw() || facing.isVertical()) return facing.vector();
        return axisOf(yaw);
    }

    public static Vec3 axisOf(float yaw) {
        double radians = Math.toRadians(yaw);
        return new Vec3(-Math.sin(radians), 0, Math.cos(radians));
    }

    private static float yawOf(Vec3 axis) {
        return (float) Math.toDegrees(Math.atan2(-axis.x, axis.z));
    }

    public static Vec3 axisAt(BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SheaveBlockEntity be) return be.axis();
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof SheaveBlock ? state.getValue(SheaveBlock.FACING).vector() : new Vec3(0, 0, 1);
    }

    public static Vec3 centerAt(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SheaveBlockEntity be ? be.center() : Vec3.atCenterOf(pos);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (hasYaw()) tag.putFloat("Yaw", yaw);
        if (offset.lengthSqr() > 1e-12) {
            CompoundTag o = new CompoundTag();
            o.putDouble("X", offset.x);
            o.putDouble("Y", offset.y);
            o.putDouble("Z", offset.z);
            tag.put("Offset", o);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        yaw = tag.contains("Yaw", Tag.TAG_ANY_NUMERIC) ? Mth.wrapDegrees(tag.getFloat("Yaw")) : Float.NaN;
        CompoundTag o = tag.getCompound("Offset");
        offset = clampOffset(new Vec3(o.getDouble("X"), o.getDouble("Y"), o.getDouble("Z")));
        syncAdjusters();
        if (level != null && level.isClientSide) RopeChains.invalidate();
    }

    @Override
    public void mapPositions(CompoundTag tag, PositionMapper mapper) {
        if (tag.contains("Yaw", Tag.TAG_ANY_NUMERIC)) tag.putFloat("Yaw", yawOf(mapper.direction(axisOf(tag.getFloat("Yaw")))));
        if (tag.contains("Offset", Tag.TAG_COMPOUND)) mapper.direction(tag.getCompound("Offset"), "X", "Y", "Z");
    }

    private void onSizeChanged(int value) {
        if (!(level instanceof ServerLevel server)) return;
        SheaveSize next = SheaveSize.values()[value];
        if (next == getBlockState().getValue(SheaveBlock.SIZE)) return;
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(SheaveBlock.SIZE, next));
        if (RopewaySavedData.get(server).refreshNode(server, worldPosition)) {
            lastAcceptedSize = next;
            return;
        }
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(SheaveBlock.SIZE, lastAcceptedSize));
        size.setValue(lastAcceptedSize.ordinal());
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && level.isClientSide) tickWobble();
    }

    private void tickWobble() {
        assert level != null;
        double range = RopewaysClientConfig.sheaveWobbleRange();
        prevWobble = wobble;
        if (range <= 0) {
            wobble = 0;
            virtualWobble.clear();
            passingClamps.clear();
            return;
        }
        Vec3 center = center();
        AABB area = new AABB(worldPosition);
        for (SheaveCurve.Shape shape : curves.owned().values())
            for (Vec3 point : shape.centers()) area = area.minmax(new AABB(point, point));
        List<Vec3> clamps = new ArrayList<>();
        for (RopewayContraptionEntity carrier : level.getEntitiesOfClass(RopewayContraptionEntity.class, area.inflate(range)))
            for (RopewayContraptionEntity.Attachment attachment : carrier.getRopeAttachments())
                clamps.add(carrier.getClampPosition(attachment));
        clamps.addAll(passingClamps);
        passingClamps.clear();
        rollFloating(level.getGameTime());
        AABB reach = area.inflate(range);
        for (Vec3 clamp : floatingLast) if (reach.contains(clamp)) clamps.add(clamp);
        for (Vec3 clamp : floatingNext) if (reach.contains(clamp)) clamps.add(clamp);

        wobble = nextWobble(wobble, center, clamps, range);

        virtualWobble.keySet().retainAll(curves.owned().keySet());
        curves.owned().forEach((partner, shape) -> {
            float[][] state = virtualWobble.get(partner);
            if (state == null || state[0].length != shape.centers().size()) {
                state = new float[2][shape.centers().size()];
                virtualWobble.put(partner, state);
            }
            for (int i = 0; i < state[0].length; i++) {
                state[1][i] = state[0][i];
                state[0][i] = nextWobble(state[0][i], shape.centers().get(i), clamps, range);
            }
        });
    }

    private static float nextWobble(float current, Vec3 center, List<Vec3> clamps, double range) {
        float target = 0;
        for (Vec3 clamp : clamps) target = Math.max(target, (float) (1 - clamp.distanceTo(center) / range));
        float next = Math.max(current * RopewaysClientConfig.sheaveWobbleDecay(), target);
        return next < 1e-3 ? 0 : next;
    }

    public static void floatingClamp(long time, Vec3 clamp) {
        rollFloating(time);
        floatingNext.add(clamp);
    }

    private static void rollFloating(long time) {
        if (time == floatingTime) return;
        floatingLast = time - floatingTime == 1 ? floatingNext : List.of();
        floatingNext = new ArrayList<>();
        floatingTime = time;
    }

    public void clampPassing(Vec3 clamp) {
        passingClamps.add(clamp);
    }

    public float getWobble(float partialTicks) {
        return Mth.lerp(partialTicks, prevWobble, wobble);
    }

    public float getVirtualWobble(BlockPos partner, int index, float partialTicks) {
        float[][] state = virtualWobble.get(partner);
        if (state == null || index >= state[0].length) return 0;
        return Mth.lerp(partialTicks, state[1][index], state[0][index]);
    }

    private RopeNode toNode() {
        double radius = getBlockState().getValue(SheaveBlock.SIZE).ropeRadius();
        return new RopeNode(worldPosition, center(), axis(), radius, 1, false, 0, 0);
    }

    private static class HeadValueBox extends ValueBoxTransform {
        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            SheaveSize size = state.getValue(SheaveBlock.SIZE);
            scale = (float) (size.head.getXsize() / 16);
            double distance = (8 - size.head.minZ + 0.25) / 16;
            Vec3 offset = level.getBlockEntity(pos) instanceof SheaveBlockEntity be ? be.getOffset() : Vec3.ZERO;
            return new Vec3(0.5, 0.5, 0.5).add(offset).add(axisAt(level, pos).scale(distance));
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            SheaveFacing facing = state.getValue(SheaveBlock.FACING);
            Vec3 v = axisAt(level, pos);
            float yRot = facing.isVertical() ? 180 : (float) Math.toDegrees(Math.atan2(v.x, v.z)) + 180;
            float xRot = facing == SheaveFacing.UP ? 90 : facing == SheaveFacing.DOWN ? 270 : 0;
            TransformStack.of(ms).rotateYDegrees(yRot).rotateXDegrees(xRot);
        }
    }

    private static class SideValueBox extends ValueBoxTransform {
        private final boolean right;

        SideValueBox(boolean right) {
            this.right = right;
        }

        @Override
        public float getScale() {
            return 0.3f;
        }

        private Vec3 side(LevelAccessor level, BlockPos pos) {
            Vec3 axis = axisAt(level, pos);
            Vec3 side = axis.cross(new Vec3(0, 1, 0));
            return side.lengthSqr() < 1e-8 ? new Vec3(1, 0, 0) : side.normalize().scale(right ? 1 : -1);
        }

        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            SheaveSize size = state.getValue(SheaveBlock.SIZE);
            Vec3 offset = level.getBlockEntity(pos) instanceof SheaveBlockEntity be ? be.getOffset() : Vec3.ZERO;
            double back = ((size.base.minZ + size.base.maxZ) / 2 - 8) / 16;
            double out = (size.base.getXsize() / 2 + 0.25) / 16;
            return new Vec3(0.5, 0.5, 0.5).add(offset).subtract(axisAt(level, pos).scale(back)).add(side(level, pos).scale(out));
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            Vec3 side = side(level, pos);
            TransformStack.of(ms).rotateYDegrees((float) Math.toDegrees(Math.atan2(side.x, side.z)) + 180);
        }
    }

    private static class AdjustBehaviour extends ScrollValueBehaviour {
        static final BehaviourType<AdjustBehaviour> YAW = new BehaviourType<>("sheave_yaw");
        static final BehaviourType<AdjustBehaviour> OFFSET = new BehaviourType<>("sheave_offset");

        private final BehaviourType<AdjustBehaviour> type;
        private final int range;
        private final String unit;

        AdjustBehaviour(BehaviourType<AdjustBehaviour> type, String label, SheaveBlockEntity be, ValueBoxTransform slot, int range, String unit) {
            super(Ropeways.CONSTANTS.translatable(label), be, slot);
            this.type = type;
            this.range = range;
            this.unit = unit;
            between(-range, range);
            withFormatter(this::signed);
            onlyActiveWhen(be::adjustable);
        }

        @Override
        public BehaviourType<?> getType() {
            return type;
        }

        @Override
        public int netId() {
            return type == YAW ? 1 : 2;
        }

        @Override
        public boolean bypassesInput(ItemStack mainhandItem) {
            return super.bypassesInput(mainhandItem) || bypasses(mainhandItem);
        }

        @Override
        public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
            return new ValueSettingsBoard(label, 2 * range, range < 10 ? 2 : 5, ImmutableList.of(Component.literal("Value")),
                    new ValueSettingsFormatter(settings -> Component.literal(signed(settings.value() - range))));
        }

        private String signed(int value) {
            return (value > 0 ? "+" : "") + value + unit;
        }

        @Override
        public ValueSettings getValueSettings() {
            return new ValueSettings(0, value + range);
        }

        @Override
        public void setValueSettings(Player player, ValueSettings valueSetting, boolean ctrlDown) {
            if (valueSetting.equals(getValueSettings())) return;
            setValue(valueSetting.value() - range);
            playFeedbackSound(this);
        }

        @Override
        public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {}

        @Override
        public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {}
    }

    @Override
    public AABB getRenderBoundingBox() {
        AABB box = RopeRenderBounds.of(this, link);
        if (supports != null)
            for (SheaveSupportBehaviour.Support support : supports.supports()) box = box.minmax(new AABB(support.pos()).inflate(1));
        if (curves == null) return box;
        for (SheaveCurve.Shape shape : curves.owned().values())
            for (Vec3 center : shape.centers()) box = box.minmax(new AABB(center, center).inflate(1));
        return box;
    }
}
