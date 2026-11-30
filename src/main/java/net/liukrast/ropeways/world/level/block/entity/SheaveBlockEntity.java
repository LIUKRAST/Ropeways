package net.liukrast.ropeways.world.level.block.entity;

import net.liukrast.ropeways.Ropeways;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import net.createmod.catnip.math.VecHelper;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveSize;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class SheaveBlockEntity extends SmartBlockEntity {
    private static final double WOBBLE_RANGE = 1f;
    private static final float WOBBLE_DECAY = 0.9f;

    public RopeLinkBehaviour link;
    public ScrollOptionBehaviour<SheaveSize> size;
    private SheaveSize lastAcceptedSize = SheaveSize.SMALL;
    private float wobble;
    private float prevWobble;

    public SheaveBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.SHEAVE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(link = new RopeLinkBehaviour(this, this::toNode));
        size = new ScrollOptionBehaviour<>(SheaveSize.class, Ropeways.CONSTANTS.translatable("sheave.size"), this, new HeadValueBox()) {
            @Override
            public boolean bypassesInput(ItemStack mainhandItem) {
                return super.bypassesInput(mainhandItem) || RopeConnectionHandler.isRopeItem(mainhandItem);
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
        prevWobble = wobble;
        Vec3 center = Vec3.atCenterOf(worldPosition);
        float target = 0;
        assert level != null;
        for (RopewayContraptionEntity carrier : level.getEntitiesOfClass(RopewayContraptionEntity.class, new AABB(worldPosition).inflate(WOBBLE_RANGE))) {
            for (RopewayContraptionEntity.Attachment attachment : carrier.getRopeAttachments()) {
                double distance = carrier.getClampPosition(attachment).distanceTo(center);
                target = Math.max(target, (float) (1 - distance / WOBBLE_RANGE));
            }
        }
        wobble = Math.max(wobble * WOBBLE_DECAY, target);
        if (wobble < 1e-3) wobble = 0;
    }

    public float getWobble(float partialTicks) {
        return Mth.lerp(partialTicks, prevWobble, wobble);
    }

    private RopeNode toNode() {
        Vec3 axis = Vec3.atLowerCornerOf(getBlockState().getValue(SheaveBlock.FACING).getNormal());
        double radius = getBlockState().getValue(SheaveBlock.SIZE).ropeRadius();
        return new RopeNode(worldPosition, Vec3.atCenterOf(worldPosition), axis, radius, 1, false, 0, 0);
    }

    private static class HeadValueBox extends ValueBoxTransform.Sided {
        private SheaveSize size = SheaveSize.SMALL;

        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            size = state.getValue(SheaveBlock.SIZE);
            scale = (float) (size.head.getXsize() / 16);
            return super.getLocalOffset(level, pos, state);
        }

        @Override
        protected Vec3 getSouthLocation() {
            return VecHelper.voxelSpace(8, 8, 16 - size.head.minZ + 0.25);
        }

        @Override
        protected boolean isSideActive(BlockState state, Direction direction) {
            return direction == state.getValue(SheaveBlock.FACING);
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        return RopeRenderBounds.of(this, link);
    }
}
