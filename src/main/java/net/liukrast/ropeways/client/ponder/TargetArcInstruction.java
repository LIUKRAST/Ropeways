package net.liukrast.ropeways.client.ponder;

import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonTurretBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Vector3f;

@OnlyIn(Dist.CLIENT)
public class TargetArcInstruction extends TickingInstruction {
    private static final int TICKS_PER_DOT = 3;

    private final Vec3 muzzle;
    private final Vec3 velocity;
    private final double flight;
    private final DustParticleOptions dust;

    public TargetArcInstruction(BlockPos cannon, BlockPos target, int color, int ticks) {
        super(false, ticks);
        muzzle = SnowCannonTurretBlockEntity.muzzle(cannon, target);
        Vec3 landing = SnowCannonTurretBlockEntity.landing(target);
        Vec3 solved = SnowCannonTurretBlockEntity.solve(muzzle, landing);
        velocity = solved == null ? Vec3.ZERO : solved;
        double horizontal = velocity.horizontalDistance();
        flight = horizontal < 1e-6 ? 0 : muzzle.subtract(landing).horizontalDistance() / horizontal;
        dust = new DustParticleOptions(new Vector3f((color >> 16 & 0xFF) / 255f, (color >> 8 & 0xFF) / 255f, (color & 0xFF) / 255f), 1);
    }

    @Override
    public void tick(PonderScene scene) {
        super.tick(scene);
        if (flight <= 0) return;
        int dots = (int) (flight / TICKS_PER_DOT) + 1;
        double spacing = flight / dots;
        double offset = ((totalTicks - remainingTicks) / (double) TICKS_PER_DOT) % spacing;
        for (int i = 0; i < dots; i++) {
            Vec3 pos = SnowCannonBlockEntity.positionAt(muzzle, velocity, offset + i * spacing);
            scene.getWorld().addParticle(dust, pos.x, pos.y, pos.z, 0, 0, 0);
        }
    }
}
