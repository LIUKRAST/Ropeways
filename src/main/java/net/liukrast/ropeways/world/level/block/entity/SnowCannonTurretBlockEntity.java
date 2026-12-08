package net.liukrast.ropeways.world.level.block.entity;

import net.createmod.catnip.animation.LerpedFloat;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class SnowCannonTurretBlockEntity extends SnowCannonBlockEntity {
    public static final float PITCH = 35;
    public static final Vec3 HEAD_PIVOT = new Vec3(.5, 10 / 16., .5);
    public static final double MUZZLE_DISTANCE = 9 / 16.;

    private @Nullable BlockPos target;
    public final LerpedFloat yaw = LerpedFloat.angular();
    public final LerpedFloat pitch = LerpedFloat.angular();

    public SnowCannonTurretBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.SNOW_CANNON_TURRET.get(), pos, state);
    }

    public static Vec3 muzzle(BlockPos cannon, @Nullable BlockPos target) {
        Vec3 pivot = Vec3.atLowerCornerOf(cannon).add(HEAD_PIVOT);
        if (target == null) return pivot;
        Vec3 horizontal = landing(target).subtract(pivot).multiply(1, 0, 1);
        if (horizontal.lengthSqr() < 1e-6) return pivot;
        double pitch = PITCH * Mth.DEG_TO_RAD;
        Vec3 direction = horizontal.normalize().scale(Math.cos(pitch)).add(0, Math.sin(pitch), 0);
        return pivot.add(direction.scale(MUZZLE_DISTANCE));
    }

    public static Vec3 landing(BlockPos target) {
        return Vec3.atBottomCenterOf(target.above());
    }

    public static @Nullable Vec3 solve(Vec3 from, Vec3 to) {
        double dx = to.x - from.x, dz = to.z - from.z, dy = to.y - from.y;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 1e-3) return null;
        double pitch = PITCH * Mth.DEG_TO_RAD;
        double cos = Math.cos(pitch), sin = Math.sin(pitch);
        double rise = distance * sin / cos - dy;
        if (rise <= 0) return null;
        double speed = Math.sqrt(GRAVITY * distance * distance / (2 * cos * cos * rise));
        return new Vec3(dx / distance * speed * cos, speed * sin + GRAVITY / 2, dz / distance * speed * cos);
    }

    public static double requiredSpeed(Vec3 velocity) {
        return Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z + Mth.square(velocity.y - GRAVITY / 2));
    }

    public static boolean inRange(BlockPos cannon, BlockPos target) {
        Vec3 velocity = solve(muzzle(cannon, target), landing(target));
        return velocity != null && requiredSpeed(velocity) <= launchSpeed(MAX_SPEED);
    }

    public @Nullable BlockPos getTarget() {
        return target;
    }

    public void setTarget(@Nullable BlockPos target) {
        this.target = target;
        setChanged();
        sendData();
    }

    @Override
    protected Vec3 localMuzzle() {
        return muzzle(worldPosition, target);
    }

    @Override
    protected @Nullable Vec3 aim(Vec3 muzzle, double speed) {
        if (target == null) return null;
        Vec3 velocity = solve(muzzle, landing(target));
        return velocity == null || requiredSpeed(velocity) > speed + 1e-6 ? null : velocity;
    }

    @Override
    protected void clientTick() {
        super.clientTick();
        Vec3 aim = getClientAim();
        if (aim == null && target != null) aim = landing(target).subtract(muzzle()).multiply(1, 0, 1);
        if (aim != null && aim.lengthSqr() > 1e-6) {
            yaw.chase(Mth.RAD_TO_DEG * Mth.atan2(-aim.x, -aim.z), .25, LerpedFloat.Chaser.EXP);
            pitch.chase(getClientAim() == null ? 0 : PITCH, .25, LerpedFloat.Chaser.EXP);
        }
        yaw.tickChaser();
        pitch.tickChaser();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (target != null) tag.put("Target", NbtUtils.writeBlockPos(target));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        target = NbtUtils.readBlockPos(tag, "Target").orElse(null);
    }
}
