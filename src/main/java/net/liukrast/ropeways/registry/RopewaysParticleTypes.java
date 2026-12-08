package net.liukrast.ropeways.registry;

import net.liukrast.ropeways.Ropeways;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class RopewaysParticleTypes {
    private static final DeferredRegister<ParticleType<?>> REGISTER = DeferredRegister.create(BuiltInRegistries.PARTICLE_TYPE, Ropeways.CONSTANTS.getModId());

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SNOW_SHOT = REGISTER.register("snow_shot", () -> new SimpleParticleType(false));

    private RopewaysParticleTypes() {}

    public static void register(IEventBus bus) {
        REGISTER.register(bus);
    }
}
