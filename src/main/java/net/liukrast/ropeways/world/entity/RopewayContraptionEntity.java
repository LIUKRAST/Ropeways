package net.liukrast.ropeways.world.entity;

import com.simibubi.create.foundation.utility.BlockHelper;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.math.VecHelper;
import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.client.ClientRopeways;
import net.liukrast.ropeways.registry.RopewaysEntityTypes;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.liukrast.ropeways.world.level.block.IronSeatBlock;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.CarrierPlan;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopePath;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class RopewayContraptionEntity extends AbstractContraptionEntity {
    private static final double HEADING_MATCH_DISTANCE = 2;
    private static final double ARRIVAL_DISTANCE = 1.5;
    private static final List<String> MULTIBLOCK_KEYS = List.of("Controller", "LastKnownPos");
    private static final EntityDataAccessor<CompoundTag> ROPE_NODES = SynchedEntityData.defineId(RopewayContraptionEntity.class, EntityDataSerializers.COMPOUND_TAG);

    public record Attachment(UUID circuit, double u, Vec3 clamp) {
        public CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Circuit", circuit);
            tag.putDouble("U", u);
            tag.putDouble("CX", clamp.x);
            tag.putDouble("CY", clamp.y);
            tag.putDouble("CZ", clamp.z);
            return tag;
        }

        public static Attachment read(CompoundTag tag) {
            return new Attachment(tag.getUUID("Circuit"), tag.getDouble("U"), new Vec3(tag.getDouble("CX"), tag.getDouble("CY"), tag.getDouble("CZ")));
        }
    }

    private final List<Attachment> attachments = new ArrayList<>();
    private final RopePath[] paths = new RopePath[2];
    private final List<List<RopeNode>> nodes = new ArrayList<>(List.of(List.of(), List.of()));
    private final Map<UUID, Boolean> ridersLeftStation = new HashMap<>();
    private Vec3[] ropeDirections = new Vec3[0];
    private Vec3[] prevRopeDirections = new Vec3[0];
    private float initialHeading;
    private float yaw;
    private float prevYaw;
    private boolean parking;

    public RopewayContraptionEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    public static RopewayContraptionEntity create(Level level, Contraption contraption, List<Attachment> attachments,
                                                  double initialHeading, List<RopeNode> primary, @Nullable List<RopeNode> secondary) {
        RopewayContraptionEntity entity = new RopewayContraptionEntity(RopewaysEntityTypes.ROPEWAY_CONTRAPTION.get(), level);
        entity.setContraption(contraption);
        entity.attachments.addAll(attachments);
        entity.initialHeading = (float) initialHeading;
        entity.setNodes(0, primary);
        if (secondary != null) entity.setNodes(1, secondary);
        return entity;
    }

    public List<Attachment> getRopeAttachments() {
        return attachments;
    }

    public RopewayContraptionEntity copy(double[] u) {
        List<UUID> circuits = new ArrayList<>();
        for (Attachment attachment : attachments) circuits.add(attachment.circuit());
        return fromTemplate(level(), stripped(), circuits, u);
    }

    private CompoundTag stripped() {
        CompoundTag tag = saveWithoutId(new CompoundTag());
        tag.remove("UUID");
        tag.remove("Passengers");
        return tag;
    }

    public CompoundTag template() {
        RopewayContraptionEntity copy = new RopewayContraptionEntity(getType(), level());
        copy.load(stripped());
        Contraption copied = copy.getContraption();
        if (copied != null) {
            IItemHandlerModifiable items = copied.getStorage().getAllItems();
            for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            IFluidHandler fluids = copied.getStorage().getFluids();
            for (int tank = 0; tank < fluids.getTanks(); tank++) fluids.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
            keepSafeBlockData(copied);
            copied.getSeatMapping().clear();
        }
        return copy.stripped();
    }

    private void keepSafeBlockData(Contraption contraption) {
        Map<BlockPos, CompoundTag> updateTags = contraption instanceof RopewayContraption ropeway ? ropeway.updateTags() : Map.of();
        Map<BlockPos, StructureTemplate.StructureBlockInfo> blocks = contraption.getBlocks();
        for (Map.Entry<BlockPos, StructureTemplate.StructureBlockInfo> entry : blocks.entrySet()) {
            StructureTemplate.StructureBlockInfo info = entry.getValue();
            if (info.nbt() == null) continue;
            CompoundTag safe = null;
            try {
                BlockEntity be = BlockEntity.loadStatic(info.pos(), info.state(), info.nbt(), registryAccess());
                if (be != null) safe = BlockHelper.prepareBlockEntityData(level(), info.state(), be);
            } catch (RuntimeException ignored) {
            }
            CompoundTag nbt = safe == null ? new CompoundTag() : safe.copy();
            if (info.nbt().contains("id")) nbt.putString("id", info.nbt().getString("id"));
            for (String key : MULTIBLOCK_KEYS)
                if (info.nbt().contains(key)) nbt.put(key, Objects.requireNonNull(info.nbt().get(key)).copy());
            nbt.remove("x");
            nbt.remove("y");
            nbt.remove("z");
            entry.setValue(new StructureTemplate.StructureBlockInfo(info.pos(), info.state(), nbt));
            if (updateTags.containsKey(info.pos())) updateTags.put(info.pos(), safeUpdateTag(info, nbt));
        }
    }

    private CompoundTag safeUpdateTag(StructureTemplate.StructureBlockInfo info, CompoundTag safe) {
        CompoundTag tag = null;
        try {
            CompoundTag full = safe.copy();
            full.putInt("x", info.pos().getX());
            full.putInt("y", info.pos().getY());
            full.putInt("z", info.pos().getZ());
            BlockEntity be = BlockEntity.loadStatic(info.pos(), info.state(), full, registryAccess());
            if (be != null) tag = be.getUpdateTag(registryAccess());
        } catch (RuntimeException ignored) {
        }
        if (tag == null) tag = safe.copy();
        if (safe.contains("Controller")) tag.put("Controller", Objects.requireNonNull(safe.get("Controller")).copy());
        return tag;
    }

    public static RopewayContraptionEntity fromTemplate(Level level, CompoundTag template, List<UUID> circuits, double[] u) {
        RopewayContraptionEntity copy = new RopewayContraptionEntity(RopewaysEntityTypes.ROPEWAY_CONTRAPTION.get(), level);
        copy.load(template);
        for (int i = 0; i < copy.attachments.size() && i < u.length && i < circuits.size(); i++) {
            Attachment attachment = copy.attachments.get(i);
            copy.attachments.set(i, new Attachment(circuits.get(i), u[i], attachment.clamp()));
        }
        return copy;
    }

    public float getInitialHeading() {
        return initialHeading;
    }

    public boolean isStoppedOnRope() {
        if (!(level() instanceof ServerLevel server) || attachments.isEmpty() || isStalled()) return false;
        RopeCircuit circuit = RopewaySavedData.get(server).circuit(attachments.getFirst().circuit());
        return circuit != null && Math.abs(circuit.speed()) < 1e-4f;
    }

    public Vec3 getClampPosition(Attachment attachment) {
        Vec3 center = VecHelper.getCenterOf(BlockPos.ZERO);
        return position().add(applyRotation(attachment.clamp().subtract(center), 1)).add(center);
    }

    private void setNodes(int i, List<RopeNode> list) {
        nodes.set(i, list);
        paths[i] = RopePath.build(list);
    }

    private CompoundTag writeNodes() {
        CompoundTag tag = new CompoundTag();
        tag.put("Primary", RopeCircuit.writeNodes(nodes.get(0)));
        tag.put("Secondary", RopeCircuit.writeNodes(nodes.get(1)));
        tag.putFloat("InitialHeading", initialHeading);
        return tag;
    }

    private void readNodes(CompoundTag tag) {
        if (tag.contains("Primary")) setNodes(0, RopeCircuit.readNodes(tag.getList("Primary", Tag.TAG_COMPOUND)));
        if (tag.contains("Secondary")) setNodes(1, RopeCircuit.readNodes(tag.getList("Secondary", Tag.TAG_COMPOUND)));
        if (tag.contains("InitialHeading")) initialHeading = tag.getFloat("InitialHeading");
    }

    @Override
    protected void tickContraption() {
        prevYaw = yaw;
        double[] s = new double[attachments.size()];
        if (level() instanceof ServerLevel server && (attachments.isEmpty() || !readServer(server, s))) {
            if (RopewaySavedData.get(server).consumeCleared(getUUID())) {
                getIndirectPassengers().forEach(e -> {
                    if (!(e instanceof Player)) e.discard();
                });
                ejectPassengers();
                discard();
            } else disassemble();
            return;
        }
        boolean moving = !attachments.isEmpty() && paths[0] != null && paths[0].isValid()
                && (!level().isClientSide || readClient(s));
        if (!moving) {
            if (level().isClientSide) prevRopeDirections = ropeDirections.clone();
            setContraptionMotion(Vec3.ZERO);
            tickActors();
            return;
        }

        if (level().isClientSide) trackRopeDirections(s);

        Vec3 target = follow(s);
        setContraptionMotion(target.subtract(position()));
        setPos(target.x, target.y, target.z);
        if (level() instanceof ServerLevel server && !server.isPositionEntityTicking(blockPosition()) && stow(server)) return;
        tickActors();
        if (!level().isClientSide) releaseArrivals(paths[0].point(s[0]));
    }

    private void releaseArrivals(Vec3 clamp) {
        if (contraption == null || !RopewaysConfig.seatAutoRelease()) return;
        double station = Double.MAX_VALUE;
        double ramp = RopewaysConfig.stationRamp();
        for (RopeNode node : nodes.getFirst())
            if (node.driver()) station = Math.min(station, clamp.distanceTo(node.center()) - node.radius());
        ridersLeftStation.keySet().removeIf(id -> getPassengers().stream().noneMatch(p -> p.getUUID().equals(id)));
        for (Entity passenger : List.copyOf(getPassengers())) {
            if (!(passenger instanceof Player) || !onIronSeat(passenger)) continue;
            if (station > ramp + ARRIVAL_DISTANCE) ridersLeftStation.put(passenger.getUUID(), true);
            else if (station <= ARRIVAL_DISTANCE && ridersLeftStation.getOrDefault(passenger.getUUID(), false)) {
                ridersLeftStation.remove(passenger.getUUID());
                passenger.stopRiding();
            }
        }
    }

    private boolean onIronSeat(Entity passenger) {
        Integer index = contraption.getSeatMapping().get(passenger.getUUID());
        if (index == null || index < 0 || index >= contraption.getSeats().size()) return false;
        StructureTemplate.StructureBlockInfo info = contraption.getBlocks().get(contraption.getSeats().get(index));
        return info != null && info.state().getBlock() instanceof IronSeatBlock;
    }

    private Vec3 follow(double[] s) {
        Vec3 heading = paths[0].heading(s[0]);
        if (heading != null) yaw = (float) (yaw + Mth.wrapDegrees(headingDegrees(heading) - initialHeading - yaw));

        Vec3 center = VecHelper.getCenterOf(BlockPos.ZERO);
        Vec3 target = Vec3.ZERO;
        for (int i = 0; i < s.length; i++) {
            RopePath path = paths[i] != null && paths[i].isValid() ? paths[i] : paths[0];
            Vec3 clamp = VecHelper.rotate(attachments.get(i).clamp().subtract(center), yaw, Direction.Axis.Y).add(center);
            target = target.add(path.point(s[i]).subtract(clamp));
        }
        return target.scale(1d / s.length);
    }

    @Nullable
    private Vec3 snap(ServerLevel server) {
        double[] s = new double[attachments.size()];
        if (attachments.isEmpty() || !readServer(server, s) || paths[0] == null || !paths[0].isValid()) return null;
        Vec3 target = follow(s);
        prevYaw = yaw;
        setPos(target.x, target.y, target.z);
        xo = xOld = target.x;
        yo = yOld = target.y;
        zo = zOld = target.z;
        return target;
    }

    private boolean park(ServerLevel server) {
        if (parking || attachments.isEmpty() || getPassengersAndSelf().anyMatch(e -> e instanceof Player)) return false;
        RopewaySavedData data = RopewaySavedData.get(server);
        RopeCircuit circuit = data.circuit(attachments.getFirst().circuit());
        RopeCircuit.Carrier carrier = circuit == null ? null : circuit.carrier(getUUID());
        if (carrier == null) return false;
        CompoundTag tag = new CompoundTag();
        if (!saveAsPassenger(tag)) return false;
        circuit.park(getUUID(), tag, position().subtract(circuit.path().point(circuit.sOf(carrier))));
        parking = true;
        data.setDirty();
        return true;
    }

    public boolean stow(ServerLevel server) {
        if (!park(server)) return false;
        getIndirectPassengers().forEach(Entity::discard);
        discard();
        return true;
    }

    public static void place(ServerLevel level, RopewayContraptionEntity entity) {
        Vec3 target = entity.snap(level);
        if (target != null && !level.isPositionEntityTicking(BlockPos.containing(target)) && entity.park(level)) return;
        level.addFreshEntity(entity);
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (getRemovalReason() == null && level() instanceof ServerLevel server && server.getServer().isRunning()) park(server);
    }

    @Override
    public boolean shouldBeSaved() {
        return !parking && super.shouldBeSaved();
    }

    public static boolean wake(ServerLevel level, CompoundTag tag) {
        Entity entity = EntityType.loadEntityRecursive(tag, level, e -> e);
        if (!(entity instanceof RopewayContraptionEntity carrier)) return true;
        Vec3 target = carrier.snap(level);
        if (target != null && !level.isPositionEntityTicking(BlockPos.containing(target))) return false;
        level.tryAddFreshEntityWithPassengers(carrier);
        return true;
    }

    public static void restore(ServerLevel level, CompoundTag tag) {
        Entity entity = EntityType.loadEntityRecursive(tag, level, e -> e);
        if (entity != null) level.tryAddFreshEntityWithPassengers(entity);
    }

    public static double headingDegrees(Vec3 heading) {
        return Math.toDegrees(Math.atan2(-heading.z, heading.x));
    }

    public Vec3 getLocalHeading(float partialTicks) {
        double angle = Math.toRadians(initialHeading + getViewYaw(partialTicks));
        return reverseRotation(new Vec3(Math.cos(angle), 0, -Math.sin(angle)), partialTicks);
    }

    private void trackRopeDirections(double[] s) {
        if (ropeDirections.length != s.length) {
            ropeDirections = new Vec3[s.length];
            prevRopeDirections = new Vec3[s.length];
        }
        for (int i = 0; i < s.length; i++) {
            RopePath path = paths[i] != null && paths[i].isValid() ? paths[i] : paths[0];
            Vec3 direction = path.direction(s[i]);
            prevRopeDirections[i] = ropeDirections[i] == null ? direction : ropeDirections[i];
            ropeDirections[i] = direction;
        }
    }

    @Nullable
    public Vec3 getRopeDirection(BlockPos localPos, float partialTicks) {
        for (int i = 0; i < attachments.size() && i < ropeDirections.length; i++) {
            if (ropeDirections[i] == null || !BlockPos.containing(attachments.get(i).clamp()).equals(localPos)) continue;
            return prevRopeDirections[i].lerp(ropeDirections[i], partialTicks).normalize();
        }
        return null;
    }

    private boolean readServer(ServerLevel server, double[] s) {
        RopewaySavedData data = RopewaySavedData.get(server);
        boolean changed = false;
        for (int i = 0; i < attachments.size(); i++) {
            RopeCircuit circuit = data.circuit(attachments.get(i).circuit());
            RopeCircuit.Carrier carrier = circuit == null ? null : circuit.carrier(getUUID());
            if (carrier == null) return false;
            s[i] = circuit.sOf(carrier);
            if (circuit.nodes() == nodes.get(i)) continue;
            if (circuit.nodes().equals(nodes.get(i))) {
                nodes.set(i, circuit.nodes());
                continue;
            }
            RopePath old = paths[i];
            setNodes(i, circuit.nodes());
            if (i == 0) keepHeadingContinuous(old, s[0]);
            changed = true;
        }
        if (changed) entityData.set(ROPE_NODES, writeNodes());
        return true;
    }

    private void keepHeadingContinuous(@Nullable RopePath old, double s) {
        if (old == null || !old.isValid() || paths[0] == null || !paths[0].isValid()) return;
        Vec3 heading = paths[0].heading(s);
        double near = old.closest(paths[0].point(s), HEADING_MATCH_DISTANCE);
        Vec3 previous = near < 0 ? null : old.heading(near);
        if (heading == null || previous == null) return;
        if (heading.dot(previous) < 0) initialHeading = Mth.wrapDegrees(initialHeading + 180);
    }

    private boolean readClient(double[] s) {
        for (int i = 0; i < attachments.size(); i++) {
            RopePath path = paths[i] != null && paths[i].isValid() ? paths[i] : paths[0];
            double phase = ClientRopeways.phaseOf(attachments.get(i).circuit());
            if (Double.isNaN(phase)) return false;
            double u = ClientRopeways.carrierU(attachments.get(i).circuit(), getUUID(), attachments.get(i).u()) + phase;
            s[i] = (u - Math.floor(u)) * path.cycle();
        }
        return true;
    }

    @Override
    public void onSyncedDataUpdated(@NotNull EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ROPE_NODES.equals(key) && level().isClientSide) readNodes(entityData.get(ROPE_NODES));
    }

    public float getViewYaw(float partialTicks) {
        return partialTicks == 1 ? yaw : Mth.rotLerp(partialTicks, prevYaw, yaw);
    }

    @Override
    public Vec3 applyRotation(Vec3 localPos, float partialTicks) {
        return VecHelper.rotate(localPos, getViewYaw(partialTicks), Direction.Axis.Y);
    }

    @Override
    public Vec3 reverseRotation(Vec3 localPos, float partialTicks) {
        return VecHelper.rotate(localPos, -getViewYaw(partialTicks), Direction.Axis.Y);
    }

    @Override
    public ContraptionRotationState getRotationState() {
        ContraptionRotationState state = new ContraptionRotationState();
        state.yRotation = yaw;
        return state;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void applyLocalTransforms(PoseStack matrixStack, float partialTicks) {
        TransformStack.of(matrixStack)
                .center()
                .rotateYDegrees(getViewYaw(partialTicks))
                .uncenter();
    }

    @Override
    protected StructureTransform makeStructureTransform() {
        return new StructureTransform(BlockPos.containing(getAnchorVec().add(.5, .5, .5)), 0, yaw, 0);
    }

    @Override
    protected float getStalledAngle() {
        return yaw;
    }

    @Override
    protected void handleStallInformation(double x, double y, double z, float angle) {
        setPosRaw(x, y, z);
        yaw = angle;
    }

    @Override
    public boolean handlePlayerInteraction(Player player, BlockPos localPos, Direction side, InteractionHand hand) {
        StructureBlockInfo info = contraption == null ? null : contraption.getBlocks().get(localPos);
        if (info != null && info.state().getBlock() instanceof CableGripBlock && player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty()) {
            if (!level().isClientSide) disassemble();
            return true;
        }
        return super.handlePlayerInteraction(player, localPos, side, hand);
    }

    @Override
    public void remove(@NotNull RemovalReason reason) {
        if (!parking && !level().isClientSide && reason.shouldDestroy() && level() instanceof ServerLevel server)
            CarrierPlan.release(RopewaySavedData.get(server), getUUID(), attachments);
        super.remove(reason);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.@NotNull Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROPE_NODES, new CompoundTag());
    }

    @Override
    protected void writeAdditional(CompoundTag tag, HolderLookup.Provider registries, boolean spawnPacket) {
        super.writeAdditional(tag, registries, spawnPacket);
        ListTag list = new ListTag();
        for (Attachment attachment : attachments) list.add(attachment.write());
        tag.put("Attachments", list);
        tag.put("RopeNodes", writeNodes());
        tag.putFloat("InitialHeading", initialHeading);
        tag.putFloat("Yaw", yaw);
    }

    @Override
    protected void readAdditional(CompoundTag tag, boolean spawnData) {
        super.readAdditional(tag, spawnData);
        attachments.clear();
        for (Tag t : tag.getList("Attachments", Tag.TAG_COMPOUND)) {
            CompoundTag at = (CompoundTag) t;
            if (!at.contains("CX")) at.putDouble("CX", 0.5);
            if (!at.contains("CY")) at.putDouble("CY", CableGripBlockEntity.CLAMP_OFFSET.y);
            if (!at.contains("CZ")) at.putDouble("CZ", 0.5);
            attachments.add(Attachment.read(at));
        }
        readNodes(tag.getCompound("RopeNodes"));
        initialHeading = tag.getFloat("InitialHeading");
        yaw = prevYaw = tag.getFloat("Yaw");
    }

    @Override
    public void teleportTo(double x, double y, double z) {}

    @Override
    @OnlyIn(Dist.CLIENT)
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {}
}
