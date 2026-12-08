package net.liukrast.ropeways.client.ponder;

import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.liukrast.ropeways.world.level.block.SnowDeposit;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class SnowShotsInstruction extends TickingInstruction {
    private final BlockPos cannon;
    private final int interval;
    private final List<Shot> inFlight = new ArrayList<>();
    private RandomSource random = RandomSource.create();

    public SnowShotsInstruction(BlockPos cannon, int ticks, int interval) {
        super(false, ticks);
        this.cannon = cannon;
        this.interval = interval;
    }

    @Override
    protected void firstTick(PonderScene scene) {
        inFlight.clear();
        random = RandomSource.create(cannon.asLong());
    }

    @Override
    public void tick(PonderScene scene) {
        super.tick(scene);
        PonderLevel world = scene.getWorld();
        boolean changed = false;
        Iterator<Shot> iterator = inFlight.iterator();
        while (iterator.hasNext()) {
            Shot shot = iterator.next();
            if (--shot.ticks > 0) continue;
            iterator.remove();
            changed |= SnowDeposit.deposit(world, shot.hit);
        }
        if (remainingTicks % interval == 0 && world.getBlockEntity(cannon) instanceof SnowCannonBlockEntity be) {
            Vec3 velocity = be.launchVelocity();
            if (velocity != null) {
                SnowCannonBlockEntity.Flight flight = SnowCannonBlockEntity.trace(world, be.muzzle(), SnowCannonBlockEntity.scatter(velocity, random));
                if (flight != null && flight.ticks() > 1) inFlight.add(new Shot(flight.hit(), flight.ticks()));
            }
        }
        if (changed) scene.forEach(WorldSectionElement.class, WorldSectionElement::queueRedraw);
    }

    private static final class Shot {
        private final BlockHitResult hit;
        private int ticks;

        private Shot(BlockHitResult hit, int ticks) {
            this.hit = hit;
            this.ticks = ticks;
        }
    }
}
