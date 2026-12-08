package net.liukrast.ropeways.world.level.block.entity;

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
import net.minecraft.core.BlockPos;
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

public class SheaveBlockEntity extends SmartBlockEntity {
    private static final double WOBBLE_RANGE = 1f;
    private static final float WOBBLE_DECAY = 0.9f;

    public RopeLinkBehaviour link;
    public SheaveCurveBehaviour curves;
    public ScrollOptionBehaviour<SheaveSize> size;
    private SheaveSize lastAcceptedSize = SheaveSize.SMALL;
    private float wobble;
    private float prevWobble;
    private final List<Vec3> passingClamps = new ArrayList<>();
    private final Map<BlockPos, float[][]> virtualWobble = new HashMap<>();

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
        Vec3 center = Vec3.atCenterOf(worldPosition);
        AABB area = new AABB(worldPosition);
        for (SheaveCurve.Shape shape : curves.owned().values())
            for (Vec3 point : shape.centers()) area = area.minmax(new AABB(point, point));
        List<Vec3> clamps = new ArrayList<>();
        for (RopewayContraptionEntity carrier : level.getEntitiesOfClass(RopewayContraptionEntity.class, area.inflate(WOBBLE_RANGE)))
            for (RopewayContraptionEntity.Attachment attachment : carrier.getRopeAttachments())
                clamps.add(carrier.getClampPosition(attachment));
        clamps.addAll(passingClamps);
        passingClamps.clear();

        prevWobble = wobble;
        wobble = nextWobble(wobble, center, clamps);

        virtualWobble.keySet().retainAll(curves.owned().keySet());
        curves.owned().forEach((partner, shape) -> {
            float[][] state = virtualWobble.get(partner);
            if (state == null || state[0].length != shape.centers().size()) {
                state = new float[2][shape.centers().size()];
                virtualWobble.put(partner, state);
            }
            for (int i = 0; i < state[0].length; i++) {
                state[1][i] = state[0][i];
                state[0][i] = nextWobble(state[0][i], shape.centers().get(i), clamps);
            }
        });
    }

    private static float nextWobble(float current, Vec3 center, List<Vec3> clamps) {
        float target = 0;
        for (Vec3 clamp : clamps) target = Math.max(target, (float) (1 - clamp.distanceTo(center) / WOBBLE_RANGE));
        float next = Math.max(current * WOBBLE_DECAY, target);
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
        Vec3 axis = getBlockState().getValue(SheaveBlock.FACING).vector();
        double radius = getBlockState().getValue(SheaveBlock.SIZE).ropeRadius();
        return new RopeNode(worldPosition, Vec3.atCenterOf(worldPosition), axis, radius, 1, false, 0, 0);
    }

    private static class HeadValueBox extends ValueBoxTransform {
        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            SheaveSize size = state.getValue(SheaveBlock.SIZE);
            scale = (float) (size.head.getXsize() / 16);
            double distance = (8 - size.head.minZ + 0.25) / 16;
            return new Vec3(0.5, 0.5, 0.5).add(state.getValue(SheaveBlock.FACING).vector().scale(distance));
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            SheaveFacing facing = state.getValue(SheaveBlock.FACING);
            Vec3 v = facing.vector();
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
