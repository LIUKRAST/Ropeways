package net.liukrast.ropeways.client.particle;

import net.liukrast.ropeways.world.level.block.entity.SnowCannonBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

@OnlyIn(Dist.CLIENT)
public class SnowShotParticle extends TextureSheetParticle {
    private static final float VANILLA_GRAVITY_SCALE = 0.04f;

    private final SpriteSet sprites;
    private int groundTicks;

    protected SnowShotParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        xd = vx;
        yd = vy;
        zd = vz;
        gravity = (float) (SnowCannonBlockEntity.GRAVITY / VANILLA_GRAVITY_SCALE);
        friction = 1;
        hasPhysics = true;
        lifetime = 200;
        quadSize *= 0.6f + random.nextFloat() * 0.6f;
        float shade = 0.9f + random.nextFloat() * 0.1f;
        setColor(shade, shade, 1);
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (!isAlive()) return;
        setSpriteFromAge(sprites);
        if (onGround || (xd == 0 && zd == 0)) {
            xd = 0;
            zd = 0;
            if (++groundTicks > 4) remove();
        }
    }

    @Override
    public @NotNull ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    @OnlyIn(Dist.CLIENT)
    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(@NotNull SimpleParticleType type, @NotNull ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new SnowShotParticle(level, x, y, z, vx, vy, vz, sprites);
        }
    }
}
