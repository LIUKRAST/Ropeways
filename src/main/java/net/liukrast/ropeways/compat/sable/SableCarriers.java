package net.liukrast.ropeways.compat.sable;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.contraptions.AssemblyException;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity.Attachment;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.CarrierPlan;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopePath;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.liukrast.ropeways.world.level.ropeway.SubLevelCarriers;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;

import java.util.*;

public final class SableCarriers implements SubLevelObserver {
    private static final String KEY = Ropeways.CONSTANTS.getModId() + ":carrier";
    private static final Map<Level, SableCarriers> BY_LEVEL = new HashMap<>();
    static final SubLevelCarriers.Backend BACKEND = new Backend();
    static final SubLevelLoadingTicketType<Unit> TICKET = SubLevelLoadingTicketType.create(Ropeways.CONSTANTS.id("cable_car"), Unit.CODEC);

    private final ServerLevel level;
    private final ServerSubLevelContainer container;
    private final Map<UUID, SubLevelCarrier> carriers = new HashMap<>();
    private final Set<UUID> pending = new HashSet<>();
    private final Map<UUID, SubLevelDisassembly> disassemblies = new HashMap<>();

    private SableCarriers(ServerSubLevelContainer container) {
        this.level = container.getLevel();
        this.container = container;
    }

    static void onContainerReady(Level level, SubLevelContainer container) {
        if (!(container instanceof ServerSubLevelContainer server)) return;
        SableCarriers carriers = new SableCarriers(server);
        BY_LEVEL.put(level, carriers);
        server.addObserver(carriers);
        for (SubLevel subLevel : server.getAllSubLevels()) carriers.pending.add(subLevel.getUniqueId());
    }

    static void onLevelUnload(LevelEvent.Unload event) {
        BY_LEVEL.remove(event.getLevel());
    }

    @Nullable
    private static SableCarriers get(Level level) {
        return BY_LEVEL.get(level);
    }

    static void physicsTick(SubLevelPhysicsSystem system, double timeStep) {
        SableCarriers carriers = get(system.getLevel());
        if (carriers != null) carriers.drive(system);
    }

    @Override
    public void onSubLevelAdded(SubLevel subLevel) {
        pending.add(subLevel.getUniqueId());
    }

    @Override
    public void onSubLevelRemoved(SubLevel subLevel, SubLevelRemovalReason reason) {
        pending.remove(subLevel.getUniqueId());
        SubLevelDisassembly disassembly = disassemblies.remove(subLevel.getUniqueId());
        if (disassembly != null) disassembly.stop();
        SubLevelCarrier carrier = carriers.remove(subLevel.getUniqueId());
        if (carrier == null) return;
        carrier.dropHandle();
        if (reason == SubLevelRemovalReason.REMOVED)
            CarrierPlan.release(RopewaySavedData.get(level), carrier.id, carrier.attachments);
    }

    @Override
    public void tick(SubLevelContainer subLevels) {
        loadPending();
        tickDisassemblies();
        if (carriers.isEmpty()) return;
        RopewaySavedData data = RopewaySavedData.get(level);
        for (SubLevelCarrier carrier : List.copyOf(carriers.values())) {
            ServerSubLevel subLevel = subLevel(carrier.id);
            if (subLevel == null) continue;
            if (!onRope(data, carrier)) {
                release(subLevel, carrier);
                continue;
            }
            updateGrips(data, carrier);
            keepLoaded(subLevel, carrier, true);
            keepHeadingContinuous(subLevel, carrier, data);
        }
    }

    private void tickDisassemblies() {
        if (disassemblies.isEmpty()) return;
        for (SubLevelDisassembly disassembly : List.copyOf(disassemblies.values())) {
            ServerSubLevel subLevel = subLevel(disassembly.subLevel);
            if (!disassembly.tick(level, subLevel)) continue;
            disassemblies.remove(disassembly.subLevel);
            if (!disassembly.failed() || subLevel == null) continue;
            try {
                BACKEND.attach(level, disassembly.anchor());
            } catch (AssemblyException ignored) {
            }
        }
    }

    private void keepLoaded(ServerSubLevel subLevel, SubLevelCarrier carrier, boolean keep) {
        if (carrier.forceLoaded != null && carrier.forceLoaded == keep) return;
        if (keep) container.addForceLoadTicket(subLevel, TICKET, Unit.INSTANCE);
        else container.removeForceLoadTicket(subLevel, TICKET, Unit.INSTANCE);
        carrier.forceLoaded = keep;
    }

    private void updateGrips(RopewaySavedData data, SubLevelCarrier carrier) {
        for (Attachment attachment : carrier.attachments) {
            RopePath path = data.linePath(attachment.circuit());
            double s = data.lineS(attachment.circuit(), carrier.id, 0);
            if (path == null || Double.isNaN(s) || !(level.getBlockEntity(BlockPos.containing(attachment.clamp())) instanceof CableGripBlockEntity grip)) continue;
            Vec3 heading = path.heading(s);
            if (heading != null) grip.setRope(path.direction(s), heading);
        }
    }

    private void clearGrips(SubLevelCarrier carrier) {
        for (Attachment attachment : carrier.attachments)
            if (level.getBlockEntity(BlockPos.containing(attachment.clamp())) instanceof CableGripBlockEntity grip) grip.setRope(null, null);
    }

    private void loadPending() {
        if (pending.isEmpty()) return;
        for (UUID id : pending) {
            ServerSubLevel subLevel = subLevel(id);
            CompoundTag tag = subLevel == null ? null : subLevel.getUserDataTag();
            if (tag == null || !tag.contains(KEY) || carriers.containsKey(id)) continue;
            SubLevelCarrier carrier = SubLevelCarrier.read(id, tag.getCompound(KEY));
            if (carrier != null) carriers.put(id, carrier);
        }
        pending.clear();
    }

    private static boolean onRope(RopewaySavedData data, SubLevelCarrier carrier) {
        for (Attachment attachment : carrier.attachments) {
            RopePath path = data.linePath(attachment.circuit());
            if (path == null || !path.isValid() || Double.isNaN(data.lineS(attachment.circuit(), carrier.id, 0))) return false;
        }
        return true;
    }

    private void keepHeadingContinuous(ServerSubLevel subLevel, SubLevelCarrier carrier, RopewaySavedData data) {
        UUID line = carrier.attachments.getFirst().circuit();
        RopePath path = data.linePath(line);
        if (path == null || path == carrier.path) return;
        boolean fresh = carrier.path == null;
        carrier.path = path;
        double s = data.lineS(line, carrier.id, 0);
        if (fresh || Double.isNaN(s)) return;
        Vec3 heading = path.heading(s);
        if (heading == null) return;
        if (Math.abs(Mth.wrapDegrees(RopewayContraptionEntity.headingDegrees(heading) - carrier.initialHeading - carrier.yaw)) <= 90) return;
        carrier.initialHeading = Mth.wrapDegrees(carrier.initialHeading + 180);
        store(subLevel, carrier);
    }

    private void drive(SubLevelPhysicsSystem system) {
        if (carriers.isEmpty()) return;
        RopewaySavedData data = RopewaySavedData.get(level);
        PhysicsPipeline pipeline = system.getPipeline();
        double partial = system.getPartialPhysicsTick();
        for (SubLevelCarrier carrier : carriers.values()) {
            ServerSubLevel subLevel = subLevel(carrier.id);
            if (subLevel == null || !onRope(data, carrier)) continue;

            Vec3 target = Vec3.ZERO;
            Vec3 heading = null;
            for (Attachment attachment : carrier.attachments) {
                RopePath path = Objects.requireNonNull(data.linePath(attachment.circuit()));
                double s = data.lineS(attachment.circuit(), carrier.id, partial);
                target = target.add(path.point(s));
                if (heading == null) heading = path.heading(s);
            }
            target = target.scale(1d / carrier.attachments.size());
            if (heading != null)
                carrier.yaw = (float) (carrier.yaw + Mth.wrapDegrees(RopewayContraptionEntity.headingDegrees(heading) - carrier.initialHeading - carrier.yaw));

            Vector3d anchor = new Vector3d(target.x, target.y, target.z);
            Vec3 clamp = carrier.localClamp();
            Vector3d local = new Vector3d(clamp.x, clamp.y, clamp.z);
            Quaterniond orientation = new Quaterniond().rotationY(Math.toRadians(carrier.yaw));

            double swingAngle = RopewaysConfig.maxSwingAngle(), swingDamping = RopewaysConfig.swingDamping(), swingStiffness = RopewaysConfig.swingStiffness();
            boolean reconfigure = carrier.handle != null && carrier.handle.isValid()
                    && (swingAngle != carrier.swingAngle || swingDamping != carrier.swingDamping || swingStiffness != carrier.swingStiffness);
            if (reconfigure) carrier.dropHandle();
            if (carrier.handle == null || !carrier.handle.isValid()) {
                if (!reconfigure) teleport(pipeline, subLevel, anchor, local, orientation);
                double gravity = Math.abs(DimensionPhysicsData.getGravity(level).y());
                double stiffness = swingStiffness + gravity / pendulumLength(subLevel, clamp);
                double damping = 2 * swingDamping * Math.sqrt(stiffness);
                carrier.handle = attach(pipeline, subLevel, carrier, anchor, local, orientation, swingAngle, swingStiffness, damping);
                carrier.swingAngle = swingAngle;
                carrier.swingDamping = swingDamping;
                carrier.swingStiffness = swingStiffness;
            } else {
                carrier.handle.setFrame1(anchor, orientation);
            }
            pipeline.wakeUp(subLevel);
        }
    }

    @Nullable
    private static GenericConstraintHandle attach(PhysicsPipeline pipeline, ServerSubLevel subLevel, SubLevelCarrier carrier, Vector3d anchor, Vector3d local,
                                                  Quaterniond orientation, double swingAngle, double swingStiffness, double swingDamping) {
        Set<ConstraintJointAxis> swing = swingAngle > 0 ? carrier.swingAxes() : EnumSet.noneOf(ConstraintJointAxis.class);
        EnumSet<ConstraintJointAxis> locked = EnumSet.allOf(ConstraintJointAxis.class);
        locked.removeAll(swing);
        GenericConstraintHandle handle = pipeline.addConstraint(null, subLevel, new GenericConstraintConfiguration(
                anchor, local, orientation, new Quaterniond(), locked));
        if (handle == null) return null;
        double limit = Math.toRadians(swingAngle);
        for (ConstraintJointAxis axis : swing) {
            handle.setLimit(axis, -limit, limit);
            handle.setMotor(axis, 0, swingStiffness, swingDamping, false, 0);
        }
        return handle;
    }

    private static double pendulumLength(ServerSubLevel subLevel, Vec3 clamp) {
        Vector3dc center = subLevel.getMassTracker().getCenterOfMass();
        if (center == null) return 1;
        return Math.max(0.25, clamp.y - center.y());
    }

    private static void teleport(PhysicsPipeline pipeline, ServerSubLevel subLevel, Vector3d anchor, Vector3d local, Quaterniond orientation) {
        Pose3d pose = subLevel.logicalPose();
        Vector3d offset = new Vector3d(local).sub(pose.rotationPoint());
        orientation.transform(offset);
        Vector3d position = new Vector3d(anchor).sub(offset);
        pose.position().set(position);
        pose.orientation().set(orientation);
        pipeline.teleport(subLevel, position, orientation);
        pipeline.resetVelocity(subLevel);
    }

    @Nullable
    private ServerSubLevel subLevel(UUID id) {
        SubLevel subLevel = container.getSubLevel(id);
        return subLevel instanceof ServerSubLevel server && !server.isRemoved() ? server : null;
    }

    private void register(ServerSubLevel subLevel, SubLevelCarrier carrier) {
        carriers.put(carrier.id, carrier);
        store(subLevel, carrier);
    }

    private static void store(ServerSubLevel subLevel, SubLevelCarrier carrier) {
        CompoundTag tag = subLevel.getUserDataTag();
        if (tag == null) tag = new CompoundTag();
        tag.put(KEY, carrier.write());
        subLevel.setUserDataTag(tag);
    }

    private void release(ServerSubLevel subLevel, SubLevelCarrier carrier) {
        carriers.remove(carrier.id);
        carrier.forceLoaded = null;
        keepLoaded(subLevel, carrier, false);
        clearGrips(carrier);
        carrier.dropHandle();
        CompoundTag tag = subLevel.getUserDataTag();
        if (tag != null) tag.remove(KEY);
        CarrierPlan.release(RopewaySavedData.get(level), carrier.id, carrier.attachments);
    }

    private static final class Backend implements SubLevelCarriers.Backend {
        @Override
        public boolean isInSubLevel(Level level, BlockPos pos) {
            return Sable.HELPER.getContaining(level, pos) != null;
        }

        @Override
        public @Nullable UUID carrierCircuit(Level level, BlockPos pos) {
            SableCarriers carriers = get(level);
            if (carriers == null || !(Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel subLevel)) return null;
            SubLevelCarrier carrier = carriers.carriers.get(subLevel.getUniqueId());
            return carrier == null ? null : carrier.attachments.getFirst().circuit();
        }

        @Override
        public boolean disassemble(ServerLevel level, BlockPos pos, @Nullable Player player) {
            SableCarriers carriers = get(level);
            if (carriers == null || !(Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel subLevel)) return false;
            if (carriers.disassemblies.containsKey(subLevel.getUniqueId())) return true;
            SubLevelCarrier carrier = carriers.carriers.get(subLevel.getUniqueId());
            if (carrier == null) return false;
            UUID playerId = player == null ? null : player.getUUID();
            String problem = SubLevelDisassembly.problem(level, subLevel);
            if (problem != null) {
                SubLevelDisassembly.tell(level, playerId, problem);
                return true;
            }
            carriers.release(subLevel, carrier);
            SubLevelDisassembly disassembly = SubLevelDisassembly.start(subLevel, pos, playerId, carriers.container.physicsSystem().getPipeline());
            if (disassembly != null) carriers.disassemblies.put(subLevel.getUniqueId(), disassembly);
            return true;
        }

        @Override
        public void attach(ServerLevel level, BlockPos grip) throws AssemblyException {
            SableCarriers carriers = get(level);
            if (carriers == null || !(Sable.HELPER.getContaining(level, grip) instanceof ServerSubLevel subLevel)) return;
            if (carriers.carriers.containsKey(subLevel.getUniqueId())) return;

            BoundingBox3ic bounds = subLevel.getPlot().getBoundingBox();
            List<BlockPos> grips = new ArrayList<>();
            grips.add(grip);
            for (BlockPos pos : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
                if (pos.equals(grip) || !(level.getBlockState(pos).getBlock() instanceof CableGripBlock)) continue;
                grips.add(pos.immutable());
                if (grips.size() > 2) throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.too_many_grips"));
            }

            Pose3d pose = subLevel.logicalPose();
            List<Vec3> worldClamps = new ArrayList<>();
            List<Vec3> localClamps = new ArrayList<>();
            for (BlockPos pos : grips) {
                Vec3 clamp = CableGripBlockEntity.clampPoint(pos);
                localClamps.add(clamp);
                worldClamps.add(pose.transformPosition(clamp));
            }
            CarrierPlan plan = CarrierPlan.of(RopewaySavedData.get(level), worldClamps, localClamps, radius(bounds, grip));

            float yaw = (float) RopewayContraptionEntity.headingDegrees(pose.transformNormal(new Vec3(1, 0, 0)));
            SubLevelCarrier carrier = new SubLevelCarrier(subLevel.getUniqueId(), plan.attachments(), (float) Mth.wrapDegrees(plan.heading() - yaw), yaw);
            carriers.register(subLevel, carrier);
            plan.commit(RopewaySavedData.get(level), carrier.id, true);
            AllSoundEvents.CONTRAPTION_ASSEMBLE.playOnServer(level, BlockPos.containing(worldClamps.getFirst()));
        }

        @Override
        public UUID assemble(ServerLevel level, BlockPos anchor, Collection<BlockPos> blocks, CarrierPlan plan) {
            SableCarriers carriers = Objects.requireNonNull(get(level));
            BoundingBox3i bounds = Objects.requireNonNull(BoundingBox3i.from(blocks));
            ServerSubLevel subLevel = SubLevelAssemblyHelper.assembleBlocks(level, anchor, blocks, bounds);
            Vec3 plotAnchor = Vec3.atLowerCornerOf(subLevel.getPlot().getCenterBlock());
            List<Attachment> attachments = new ArrayList<>();
            for (Attachment attachment : plan.attachments())
                attachments.add(new Attachment(attachment.circuit(), attachment.u(), attachment.clamp().add(plotAnchor)));
            carriers.register(subLevel, new SubLevelCarrier(subLevel.getUniqueId(), attachments, (float) plan.heading(), 0));
            return subLevel.getUniqueId();
        }

        @Override
        @Nullable
        public Quaternionf orientation(Level level, BlockPos pos, float partialTicks) {
            SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
            if (subLevel == null) return null;
            Quaterniond from = new Quaterniond(subLevel.lastPose().orientation());
            Quaterniond to = new Quaterniond(subLevel.logicalPose().orientation());
            Quaterniond mixed = from.slerp(to, partialTicks);
            return new Quaternionf((float) mixed.x, (float) mixed.y, (float) mixed.z, (float) mixed.w);
        }

        @Override
        public boolean canTransfer(ServerLevel level, UUID id) {
            SableCarriers carriers = get(level);
            SubLevelCarrier carrier = carriers == null ? null : carriers.carriers.get(id);
            return carrier != null && carrier.attachments.size() == 1 && carriers.subLevel(id) != null;
        }

        @Override
        public void transfer(ServerLevel level, UUID id, UUID line, double u) {
            SableCarriers carriers = get(level);
            SubLevelCarrier carrier = carriers == null ? null : carriers.carriers.get(id);
            ServerSubLevel subLevel = carrier == null ? null : carriers.subLevel(id);
            if (subLevel == null) return;
            carrier.attachments = List.of(new Attachment(line, u, carrier.attachments.getFirst().clamp()));
            carriers.keepHeadingContinuous(subLevel, carrier, RopewaySavedData.get(level));
            store(subLevel, carrier);
        }

        @Override
        public Vec3 toWorld(Level level, Vec3 point) {
            return Sable.HELPER.projectOutOfSubLevel(level, point);
        }

        private static double radius(BoundingBox3ic bounds, BlockPos grip) {
            double minX = bounds.minX() - grip.getX() - 0.5, maxX = bounds.maxX() + 1 - grip.getX() - 0.5;
            double minZ = bounds.minZ() - grip.getZ() - 0.5, maxZ = bounds.maxZ() + 1 - grip.getZ() - 0.5;
            double r = 0;
            for (double x : new double[]{minX, maxX})
                for (double z : new double[]{minZ, maxZ}) r = Math.max(r, Math.hypot(x, z));
            return r;
        }
    }
}
