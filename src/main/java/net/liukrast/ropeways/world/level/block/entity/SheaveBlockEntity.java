package net.liukrast.ropeways.world.level.block.entity;

import net.liukrast.ropeways.RopewaysClientConfig;
import net.liukrast.ropeways.Ropeways;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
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

    public RopeLinkBehaviour link;
    public SheaveCurveBehaviour curves;
    public ScrollOptionBehaviour<SheaveSize> size;
    private SheaveSize lastAcceptedSize = SheaveSize.SMALL;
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
        size = new ScrollOptionBehaviour<>(SheaveSize.class, Ropeways.CONSTANTS.translatable("sheave.size"), this, new HeadValueBox()) {
            @Override
            public boolean bypassesInput(ItemStack mainhandItem) {
                return super.bypassesInput(mainhandItem) || RopeConnectionHandler.isCableItem(mainhandItem) || mainhandItem.getItem() instanceof SheaveItem;
            }
        };
        size.value = getBlockState().getValue(SheaveBlock.SIZE).ordinal();
        size.withCallback(this::onSizeChanged);
        behaviours.add(size);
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
        offset = new Vec3(Mth.clamp(o.getDouble("X"), -MAX_OFFSET, MAX_OFFSET), Mth.clamp(o.getDouble("Y"), -MAX_OFFSET, MAX_OFFSET),
                Mth.clamp(o.getDouble("Z"), -MAX_OFFSET, MAX_OFFSET));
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

    @Override
    public AABB getRenderBoundingBox() {
        AABB box = RopeRenderBounds.of(this, link);
        if (curves == null) return box;
        for (SheaveCurve.Shape shape : curves.owned().values())
            for (Vec3 center : shape.centers()) box = box.minmax(new AABB(center, center).inflate(1));
        return box;
    }
}
