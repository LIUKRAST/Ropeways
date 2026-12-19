package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.IDisplayAssemblyExceptions;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import net.liukrast.blocknet.api.BlockNetConfigurable;
import net.liukrast.blocknet.api.setting.BlockNetSettings;
import net.liukrast.blocknet.api.setting.BooleanSetting;
import net.liukrast.blocknet.api.setting.EnumSetting;
import net.liukrast.blocknet.api.setting.SettingCategory;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.level.block.state.properties.CableGripMode;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.liukrast.ropeways.world.entity.RopewayContraption;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.liukrast.ropeways.world.level.block.state.properties.GripStyle;
import net.liukrast.ropeways.world.level.ropeway.CarrierPlan;
import net.liukrast.ropeways.world.level.ropeway.SubLevelCarriers;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public class CableGripBlockEntity extends SmartBlockEntity implements IDisplayAssemblyExceptions, IHaveGoggleInformation, BlockNetConfigurable {
    public static final SettingCategory SETTINGS = new SettingCategory(Ropeways.CONSTANTS.id("cable_grip"));
    private static final String STYLE_KEY = "Style";

    private final BlockNetSettings settings = new BlockNetSettings();
    private final EnumSetting<GripStyle> style = settings.add("style", new EnumSetting<>(SETTINGS, GripStyle.STANDARD));
    private final BooleanSetting flipped = settings.add("flipped", new BooleanSetting(SETTINGS, false));

    private static final double ROPE_RESYNC = Math.cos(Math.toRadians(0.5));
    private static final double ROPE_BLEND_TICKS = 2;

    private boolean assembleNextTick;
    @Nullable private Vec3 rope;
    @Nullable private Vec3 ropeHeading;
    @Nullable private Vec3 prevRope;
    @Nullable private Vec3 prevRopeHeading;
    private long ropeTime;
    @Nullable private Player assembler;
    protected AssemblyException lastException;

    public CableGripBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.CABLE_GRIP.get(), pos, state);
    }

    @Nullable private ScrollOptionBehaviour<CableGripMode> mode;

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        if (SubLevelCarriers.backend() == null) return;
        mode = new ScrollOptionBehaviour<>(CableGripMode.class, Ropeways.CONSTANTS.translatable("cable_grip.mode"), this, new ModeValueBox());
        mode.onlyActiveWhen(() -> !inSubLevel());
        behaviours.add(mode);
    }

    private boolean inSubLevel() {
        SubLevelCarriers.Backend backend = SubLevelCarriers.backend();
        return backend != null && level != null && backend.isInSubLevel(level, worldPosition);
    }

    @Override
    public BlockNetSettings getSettings() {
        return settings;
    }

    @Override
    public ResourceLocation getTheme() {
        return Ropeways.CONSTANTS.id("ropeways");
    }

    @Override
    public boolean hasSidebar() {
        return false;
    }

    @Override
    public void onSettingsChanged() {
        if (level == null || level.isClientSide) return;
        BlockState state = getBlockState();
        BlockState changed = state.setValue(CableGripBlock.STYLE, style.get()).setValue(CableGripBlock.FLIPPED, flipped.get());
        if (changed != state) level.setBlock(worldPosition, changed, Block.UPDATE_ALL);
        setChanged();
        sendData();
    }

    public CableGripMode mode() {
        return mode == null ? CableGripMode.CONTRAPTION : mode.get();
    }

    public static final Vec3 CLAMP_OFFSET = new Vec3(0.5, 9 / 16d, 0.5);

    public static Vec3 clampPoint(BlockPos gripPos) {
        return Vec3.atLowerCornerOf(gripPos).add(CLAMP_OFFSET);
    }

    public void setRope(@Nullable Vec3 direction, @Nullable Vec3 heading) {
        if (direction == null || heading == null) {
            if (rope == null) return;
            rope = null;
            ropeHeading = null;
            sendData();
            return;
        }
        if (rope != null && ropeHeading != null && rope.dot(direction) > ROPE_RESYNC && ropeHeading.dot(heading) > ROPE_RESYNC) return;
        rope = direction;
        ropeHeading = heading;
        sendData();
    }

    @Nullable
    public Vec3 ropeDirection(float partialTicks) {
        return blend(prevRope, rope, partialTicks);
    }

    @Nullable
    public Vec3 ropeHeading(float partialTicks) {
        return blend(prevRopeHeading, ropeHeading, partialTicks);
    }

    @Nullable
    private Vec3 blend(@Nullable Vec3 from, @Nullable Vec3 to, float partialTicks) {
        if (to == null || from == null || level == null) return to;
        double t = Math.min(1, Math.max(0, (level.getGameTime() + partialTicks - ropeTime) / ROPE_BLEND_TICKS));
        Vec3 mixed = from.lerp(to, t);
        return mixed.lengthSqr() < 1e-8 ? to : mixed.normalize();
    }

    private static void putVec(CompoundTag tag, String key, Vec3 v) {
        CompoundTag c = new CompoundTag();
        c.putDouble("X", v.x);
        c.putDouble("Y", v.y);
        c.putDouble("Z", v.z);
        tag.put(key, c);
    }

    @Nullable
    private static Vec3 getVec(CompoundTag tag, String key) {
        if (!tag.contains(key)) return null;
        CompoundTag c = tag.getCompound(key);
        return new Vec3(c.getDouble("X"), c.getDouble("Y"), c.getDouble("Z"));
    }

    public void queueAssembly(@Nullable Player player) {
        assembleNextTick = true;
        assembler = player;
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && level.isClientSide && rope != null) {
            SubLevelCarriers.Backend backend = SubLevelCarriers.backend();
            if (backend != null) SheaveBlockEntity.floatingClamp(level.getGameTime(), backend.toWorld(level, clampPoint(worldPosition)));
        }
        if (level == null || level.isClientSide || !assembleNextTick) return;
        assembleNextTick = false;
        try {
            lastException = null;
            tryAssemble();
        } catch (AssemblyException e) {
            lastException = e;
            if (assembler != null) assembler.displayClientMessage(e.component, true);
        }
        assembler = null;
        sendData();
    }

    private void tryAssemble() throws AssemblyException {
        if (!(level instanceof ServerLevel server)) return;
        SubLevelCarriers.Backend subLevels = SubLevelCarriers.backend();
        if (subLevels != null && subLevels.isInSubLevel(server, worldPosition)) {
            subLevels.attach(server, worldPosition);
            return;
        }
        Assembly assembly = prepare(server, worldPosition);
        if (assembly == null) return;

        if (subLevels != null && mode() == CableGripMode.PHYSICS) {
            List<BlockPos> blocks = new ArrayList<>();
            for (BlockPos local : assembly.contraption().getBlocks().keySet()) blocks.add(local.offset(worldPosition));
            assembly.plan().commit(RopewaySavedData.get(server), subLevels.assemble(server, worldPosition, blocks, assembly.plan()), true);
        } else {
            spawn(server, worldPosition, assembly);
        }
        AllSoundEvents.CONTRAPTION_ASSEMBLE.playOnServer(level, worldPosition);
    }

    public record Assembly(RopewayContraption contraption, CarrierPlan plan) {}

    @Nullable
    public static Assembly prepare(ServerLevel level, BlockPos pos) throws AssemblyException {
        RopewayContraption contraption = new RopewayContraption();
        if (!contraption.assemble(level, pos)) return null;
        if (contraption.getBlocks().isEmpty()) return null;

        List<BlockPos> grips = new ArrayList<>();
        for (StructureBlockInfo info : contraption.getBlocks().values())
            if (info.state().getBlock() instanceof CableGripBlock) grips.add(info.pos());
        grips.sort(Comparator.comparing(p -> !p.equals(BlockPos.ZERO)));
        List<Vec3> worldClamps = new ArrayList<>();
        List<Vec3> localClamps = new ArrayList<>();
        for (BlockPos local : grips) {
            worldClamps.add(clampPoint(local.offset(pos)));
            localClamps.add(clampPoint(local));
        }
        return new Assembly(contraption, CarrierPlan.of(RopewaySavedData.get(level), worldClamps, localClamps, contraption.horizontalRadius()));
    }

    public static RopewayContraptionEntity spawn(ServerLevel level, BlockPos pos, Assembly assembly) {
        RopewayContraption contraption = assembly.contraption();
        CarrierPlan plan = assembly.plan();
        contraption.startMoving(level);
        contraption.removeBlocksFromWorld(level, BlockPos.ZERO);
        RopewayContraptionEntity entity = RopewayContraptionEntity.create(level, contraption, plan.attachments(), plan.heading(),
                plan.primary().nodes(), plan.secondary() == null ? null : plan.secondary().nodes());
        entity.setPos(pos.getX(), pos.getY(), pos.getZ());
        plan.commit(RopewaySavedData.get(level), entity.getUUID(), false);
        level.addFreshEntity(entity);
        return entity;
    }

    private static final class ModeValueBox extends ValueBoxTransform.Sided {
        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            GripStyle style = state.hasProperty(CableGripBlock.STYLE) ? state.getValue(CableGripBlock.STYLE) : GripStyle.STANDARD;
            return style.valueBox(state.hasProperty(CableGripBlock.FLIPPED) && state.getValue(CableGripBlock.FLIPPED));
        }

        @Override
        protected Vec3 getSouthLocation() {
            return GripStyle.STANDARD.valueBox();
        }

        @Override
        public float getScale() {
            return 5 / 16f;
        }

        @Override
        protected boolean isSideActive(BlockState state, Direction direction) {
            return direction == Direction.UP;
        }

        @Override
        public boolean testHit(LevelAccessor level, BlockPos pos, BlockState state, Vec3 localHit) {
            return isSideActive(state, getSide()) && ValueBoxHits.onFace(getLocalOffset(level, pos, state), localHit, getSide(), getScale());
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return addExceptionToTooltip(tooltip);
    }

    @Override
    public AssemblyException getLastAssemblyException() {
        return lastException;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        AssemblyException.write(tag, registries, lastException);
        settings.save(tag, registries);
        if (clientPacket && rope != null && ropeHeading != null) {
            putVec(tag, "Rope", rope);
            putVec(tag, "RopeHeading", ropeHeading);
        }
        super.write(tag, registries, clientPacket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        lastException = AssemblyException.read(tag, registries);
        settings.load(tag, registries);
        if (!clientPacket && !tag.contains(STYLE_KEY) && getBlockState().hasProperty(CableGripBlock.STYLE)) {
            style.set(getBlockState().getValue(CableGripBlock.STYLE));
            flipped.set(getBlockState().getValue(CableGripBlock.FLIPPED));
        }
        if (clientPacket) {
            prevRope = ropeDirection(0);
            prevRopeHeading = ropeHeading(0);
            rope = getVec(tag, "Rope");
            ropeHeading = getVec(tag, "RopeHeading");
            if (rope == null) prevRope = prevRopeHeading = null;
            ropeTime = level == null ? 0 : level.getGameTime();
        }
        super.read(tag, registries, clientPacket);
    }
}
