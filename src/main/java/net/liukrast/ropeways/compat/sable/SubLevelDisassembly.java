package net.liukrast.ropeways.compat.sable;

import net.liukrast.ropeways.world.level.ropeway.CubicChunks;
import com.simibubi.create.AllSoundEvents;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.FreeConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FreeConstraintHandle;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.ServerLevelPlot;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.level.ropeway.LineBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class SubLevelDisassembly {
    private static final double LINEAR_STIFFNESS = 1000;
    private static final double LINEAR_DAMPING = 50;
    private static final double ANGULAR_STIFFNESS = 13000;
    private static final double ANGULAR_DAMPING = 1000;
    private static final int MAX_TICKS = 100;
    private static final double DEGREE_TOLERANCE = 4;
    private static final double POSITION_TOLERANCE = 0.2;
    private static final int READY_TICKS = 5;
    private static final double MAX_VELOCITY = 5;
    private static final double MAX_ANGULAR_VELOCITY = Math.PI / 2;

    final UUID subLevel;
    private final BlockPos anchor;
    @Nullable private final UUID player;
    private final int turns;
    private final Quaterniond orientation;
    @Nullable private FreeConstraintHandle constraint;
    private int ticks;
    private int ready;
    private boolean failed;

    private SubLevelDisassembly(ServerSubLevel subLevel, BlockPos anchor, @Nullable UUID player, PhysicsPipeline pipeline) {
        this.subLevel = subLevel.getUniqueId();
        this.anchor = anchor;
        this.player = player;
        Quaterniond current = new Quaterniond(subLevel.logicalPose().orientation());
        double d = current.y();
        double yaw = 2 * Math.atan2(-d, current.w());
        turns = -Mth.floor(yaw / (Math.PI / 2) + 0.5);
        orientation = new Quaterniond().rotateY(turns * Math.PI / 2);
        Vector3d center = subLevel.getMassTracker().getCenterOfMass() == null
                ? new Vector3d(subLevel.logicalPose().rotationPoint())
                : new Vector3d(subLevel.getMassTracker().getCenterOfMass());
        constraint = pipeline.addConstraint(null, subLevel, new FreeConstraintConfiguration(new Vector3d(), center.floor().add(0.5, 0.5, 0.5), orientation));
        if (constraint == null) return;
        for (ConstraintJointAxis axis : new ConstraintJointAxis[]{ConstraintJointAxis.ANGULAR_X, ConstraintJointAxis.ANGULAR_Y, ConstraintJointAxis.ANGULAR_Z})
            constraint.setMotor(axis, 0, ANGULAR_STIFFNESS, ANGULAR_DAMPING, false, 0);
        for (ConstraintJointAxis axis : new ConstraintJointAxis[]{ConstraintJointAxis.LINEAR_X, ConstraintJointAxis.LINEAR_Y, ConstraintJointAxis.LINEAR_Z})
            constraint.setMotor(axis, 0, 0.000001, LINEAR_DAMPING, false, 0);
    }

    @Nullable
    static String problem(ServerLevel level, ServerSubLevel subLevel) {
        BoundingBox3dc bounds = subLevel.boundingBox();
        BlockPos center = BlockPos.containing((bounds.minX() + bounds.maxX()) / 2, (bounds.minY() + bounds.maxY()) / 2, (bounds.minZ() + bounds.maxZ()) / 2);
        boolean cubic = CubicChunks.covers(level, center);
        if (cubic ? !level.isInWorldBounds(center.atY(Mth.floor(bounds.minY()))) || !level.isInWorldBounds(center.atY(Mth.floor(bounds.maxY())))
                : bounds.maxY() > level.getMaxBuildHeight() || bounds.minY() < level.getMinBuildHeight()) return "out_of_world";
        RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
        if (handle != null && (handle.getLinearVelocity(new Vector3d()).lengthSquared() > MAX_VELOCITY * MAX_VELOCITY
                || handle.getAngularVelocity(new Vector3d()).lengthSquared() > MAX_ANGULAR_VELOCITY * MAX_ANGULAR_VELOCITY))
            return "too_fast";
        if (cubic) return null;
        int minX = (Mth.floor(bounds.minX()) >> 4) - 1, maxX = (Mth.floor(bounds.maxX()) >> 4) + 1;
        int minY = (Mth.floor(bounds.minY()) >> 4) - 1, maxY = (Mth.floor(bounds.maxY()) >> 4) + 1;
        int minZ = (Mth.floor(bounds.minZ()) >> 4) - 1, maxZ = (Mth.floor(bounds.maxZ()) >> 4) + 1;
        for (int x = minX; x <= maxX; x++)
            for (int z = minZ; z <= maxZ; z++) {
                LevelChunk chunk = level.getChunk(x, z);
                for (int y = minY; y <= maxY; y++) {
                    int index = chunk.getSectionIndexFromSectionY(y);
                    if (index >= 0 && index < chunk.getSectionsCount() && !chunk.getSection(index).hasOnlyAir()) return null;
                }
            }
        return "mid_air";
    }

    static void tell(ServerLevel level, @Nullable UUID player, String problem) {
        Player target = player == null ? null : level.getPlayerByUUID(player);
        if (target != null)
            target.displayClientMessage(Ropeways.CONSTANTS.translatable("disassembly." + problem).withStyle(ChatFormatting.RED), true);
    }

    @Nullable
    static SubLevelDisassembly start(ServerSubLevel subLevel, BlockPos anchor, @Nullable UUID player, PhysicsPipeline pipeline) {
        SubLevelDisassembly disassembly = new SubLevelDisassembly(subLevel, anchor, player, pipeline);
        return disassembly.constraint == null ? null : disassembly;
    }

    boolean tick(ServerLevel level, @Nullable ServerSubLevel subLevel) {
        if (subLevel == null || constraint == null || !constraint.isValid()) {
            stop();
            return true;
        }
        if (++ticks >= MAX_TICKS) {
            tell(level, player, "not_aligned");
            failed = true;
            stop();
            return true;
        }
        Pose3d pose = subLevel.logicalPose();
        double angle = pose.orientation().div(orientation, new Quaterniond()).angle();
        Vector3d current = pose.transformPosition(new Vector3d(pose.rotationPoint()).floor().add(0.5, 0.5, 0.5));
        Vector3d goal = current.floor(new Vector3d()).add(0.5, 0.5, 0.5);
        Vector3d localGoal = orientation.transformInverse(goal, new Vector3d());
        constraint.setMotor(ConstraintJointAxis.LINEAR_X, localGoal.x, LINEAR_STIFFNESS, LINEAR_DAMPING, false, 0);
        constraint.setMotor(ConstraintJointAxis.LINEAR_Y, localGoal.y, LINEAR_STIFFNESS, LINEAR_DAMPING, false, 0);
        constraint.setMotor(ConstraintJointAxis.LINEAR_Z, localGoal.z, LINEAR_STIFFNESS, LINEAR_DAMPING, false, 0);
        if (Math.toDegrees(Math.abs(angle)) <= DEGREE_TOLERANCE && current.distance(goal) < POSITION_TOLERANCE) ready++;
        else ready = 0;
        if (ready <= READY_TICKS) return false;
        String problem = problem(level, subLevel);
        if (problem == null && hitsLine(level, subLevel)) problem = "blocked";
        if (problem != null) {
            tell(level, player, problem);
            failed = true;
            stop();
            return true;
        }
        stop();
        place(level, subLevel);
        return true;
    }

    private boolean hitsLine(ServerLevel level, ServerSubLevel subLevel) {
        SubLevelAssemblyHelper.AssemblyTransform transform = transform(level, goal(subLevel), rotation(turns));
        BoundingBox3ic bounds = subLevel.getPlot().getBoundingBox();
        for (BlockPos pos : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ()))
            if (!level.getBlockState(pos).isAir() && LineBlocks.contains(level.getBlockState(transform.apply(pos.immutable())))) return true;
        return false;
    }

    private BlockPos goal(ServerSubLevel subLevel) {
        return BlockPos.containing(subLevel.logicalPose().transformPosition(Vec3.atCenterOf(anchor)));
    }

    private SubLevelAssemblyHelper.AssemblyTransform transform(ServerLevel level, BlockPos goal, Rotation rotation) {
        return new SubLevelAssemblyHelper.AssemblyTransform(anchor, goal, rotation == Rotation.NONE ? 0 : 4 - rotation.ordinal(), rotation, level);
    }

    private void place(ServerLevel level, ServerSubLevel subLevel) {
        BlockPos goal = goal(subLevel);
        Rotation rotation = rotation(turns);
        if (ModList.get().isLoaded("simulated")) {
            SimulatedDisassembly.place(level, subLevel, anchor, goal, rotation);
            return;
        }
        BoundingBox3ic bounds = subLevel.getPlot().getBoundingBox();
        BoundingBox3i plotBounds = new BoundingBox3i(bounds);
        SubLevelAssemblyHelper.AssemblyTransform transform = transform(level, goal, rotation);
        List<BlockPos> blocks = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ()))
            if (!level.getBlockState(p).isAir()) blocks.add(p.immutable());
        AllSoundEvents.CONTRAPTION_DISASSEMBLE.playOnServer(level, goal);
        if (!blocks.isEmpty()) {
            if (subLevel.getPlot() instanceof ServerLevelPlot plot) plot.kickAllEntities();
            SubLevelAssemblyHelper.moveBlocks(level, transform, blocks);
        }
        SubLevelAssemblyHelper.moveTrackingPoints(level, plotBounds, null, transform);
        subLevel.markRemoved();
    }

    private static Rotation rotation(int turns) {
        return switch (Math.floorMod(turns, 4)) {
            case 1 -> Rotation.COUNTERCLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.CLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    boolean failed() {
        return failed;
    }

    BlockPos anchor() {
        return anchor;
    }

    void stop() {
        if (constraint != null && constraint.isValid()) constraint.remove();
        constraint = null;
    }
}
