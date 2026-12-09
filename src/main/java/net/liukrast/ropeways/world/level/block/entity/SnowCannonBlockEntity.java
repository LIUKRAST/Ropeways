package net.liukrast.ropeways.world.level.block.entity;

import net.liukrast.ropeways.RopewaysClientConfig;
import net.liukrast.ropeways.RopewaysConfig;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import net.createmod.catnip.math.VecHelper;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.registry.RopewaysParticleTypes;
import net.liukrast.ropeways.registry.RopewaysSoundEvents;
import net.liukrast.ropeways.world.level.block.SnowCannonBlock;
import net.liukrast.ropeways.world.level.block.SnowDeposit;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class SnowCannonBlockEntity extends KineticBlockEntity {
    public static final double GRAVITY = 0.05;
    public static final float MAX_SPEED = 256;
    private static final double SPREAD = 0.18;
    private static final double SPEED_SPREAD = 0.06;
    private static final int MAX_FLIGHT_TICKS = 200;
    private static final double MUZZLE_DISTANCE = .6;
    private static final int SOUND_INTERVAL = 4;

    protected SmartFluidTankBehaviour tank;
    private final List<Shot> inFlight = new ArrayList<>();
    private int cooldown;
    private @Nullable Vec3 clientAim;

    public SnowCannonBlockEntity(BlockPos pos, BlockState state) {
        this(RopewaysBlockEntityTypes.SNOW_CANNON.get(), pos, state);
    }

    protected SnowCannonBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        tank = SmartFluidTankBehaviour.single(this, RopewaysConfig.snowCannonTank()).forbidExtraction();
        tank.getPrimaryHandler().setValidator(stack -> stack.getFluid().is(FluidTags.WATER));
        behaviours.add(tank);
    }

    public IFluidHandler getFluidHandler() {
        return tank.getCapability();
    }

    public Vec3 toWorld(Vec3 local) {
        return local;
    }

    protected Vec3 localDirection() {
        return Vec3.atLowerCornerOf(getBlockState().getValue(SnowCannonBlock.FACING).getNormal());
    }

    protected Vec3 localMuzzle() {
        return VecHelper.getCenterOf(worldPosition).add(localDirection().scale(MUZZLE_DISTANCE));
    }

    protected @Nullable Vec3 aim(Vec3 muzzle, double speed) {
        Vec3 center = VecHelper.getCenterOf(worldPosition);
        return toWorld(center.add(localDirection())).subtract(toWorld(center)).normalize().scale(speed);
    }

    public Vec3 muzzle() {
        return toWorld(localMuzzle());
    }

    public static double launchSpeed(float rpm) {
        return Math.sqrt(GRAVITY * RopewaysConfig.snowCannonRange() * Math.min(Math.abs(rpm), MAX_SPEED) / MAX_SPEED);
    }

    public double launchSpeed() {
        return launchSpeed(getSpeed());
    }

    public @Nullable Vec3 launchVelocity() {
        if (getSpeed() == 0 || isOverStressed()) return null;
        return aim(muzzle(), launchSpeed());
    }

    public @Nullable Vec3 getClientAim() {
        return clientAim;
    }

    public boolean hasWater() {
        return tank.getPrimaryHandler().getFluidAmount() >= Math.max(1, RopewaysConfig.snowCannonWaterPerShot());
    }

    public int shotInterval() {
        return Mth.clamp(Math.round(2 * MAX_SPEED / Math.max(Math.abs(getSpeed()), 1)), 2, 40);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) return;
        if (level.isClientSide) {
            clientTick();
            return;
        }
        landShots();
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (!hasWater()) return;
        Vec3 velocity = launchVelocity();
        if (velocity == null) return;
        Flight flight = trace(level, muzzle(), scatter(velocity, level.random));
        if (flight != null && flight.ticks() <= 1) return;
        tank.getPrimaryHandler().drain(RopewaysConfig.snowCannonWaterPerShot(), IFluidHandler.FluidAction.EXECUTE);
        if (flight != null) inFlight.add(new Shot(flight.hit(), flight.ticks()));
        cooldown = shotInterval();
    }

    private void landShots() {
        Iterator<Shot> iterator = inFlight.iterator();
        while (iterator.hasNext()) {
            Shot shot = iterator.next();
            if (--shot.ticks > 0) continue;
            iterator.remove();
            SnowDeposit.deposit(level, shot.hit);
        }
    }

    protected void clientTick() {
        clientAim = hasWater() ? launchVelocity() : null;
        if (clientAim == null) return;
        Vec3 muzzle = muzzle();
        RandomSource random = level.random;
        if (level.getGameTime() % Math.max(shotInterval(), SOUND_INTERVAL) == 0)
            level.playLocalSound(muzzle.x, muzzle.y, muzzle.z, RopewaysSoundEvents.SNOW_CANNON_SHOOT.get(), SoundSource.BLOCKS,
                    .5f, .8f + random.nextFloat() * .4f, false);
        for (int i = 0; i < RopewaysClientConfig.snowParticles(); i++) {
            Vec3 velocity = scatter(clientAim, random);
            level.addParticle(RopewaysParticleTypes.SNOW_SHOT.get(), muzzle.x, muzzle.y, muzzle.z, velocity.x, velocity.y, velocity.z);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean kinetic = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return containedFluidTooltip(tooltip, isPlayerSneaking, tank.getCapability()) || kinetic;
    }

    public static Vec3 scatter(Vec3 velocity, RandomSource random) {
        double speed = velocity.length();
        if (speed < 1e-6) return velocity;
        Vec3 direction = velocity.scale(1 / speed);
        Vec3 side = direction.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-6) side = new Vec3(1, 0, 0);
        side = side.normalize();
        Vec3 up = side.cross(direction);
        double radius = SPREAD * Math.sqrt(random.nextDouble());
        double angle = random.nextDouble() * Math.PI * 2;
        Vec3 scattered = direction.add(side.scale(radius * Math.cos(angle))).add(up.scale(radius * Math.sin(angle))).normalize();
        return scattered.scale(speed * (1 + SPEED_SPREAD * (random.nextDouble() * 2 - 1)));
    }

    public static Vec3 positionAt(Vec3 from, Vec3 velocity, double ticks) {
        return from.add(velocity.x * ticks, (velocity.y - GRAVITY / 2) * ticks - GRAVITY * ticks * ticks / 2, velocity.z * ticks);
    }

    public static @Nullable Flight trace(Level level, Vec3 from, Vec3 velocity) {
        Vec3 pos = from;
        Vec3 motion = velocity;
        for (int tick = 1; tick <= MAX_FLIGHT_TICKS; tick++) {
            motion = motion.subtract(0, GRAVITY, 0);
            Vec3 next = pos.add(motion);
            if (!level.isLoaded(BlockPos.containing(next))) return null;
            BlockHitResult hit = level.clip(new ClipContext(pos, next, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, CollisionContext.empty()));
            if (hit.getType() != HitResult.Type.MISS) return new Flight(hit, tick);
            pos = next;
        }
        return null;
    }

    public record Flight(BlockHitResult hit, int ticks) {}

    private static final class Shot {
        private final BlockHitResult hit;
        private int ticks;

        private Shot(BlockHitResult hit, int ticks) {
            this.hit = hit;
            this.ticks = ticks;
        }
    }
}
