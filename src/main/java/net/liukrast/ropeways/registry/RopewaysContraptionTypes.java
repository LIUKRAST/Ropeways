package net.liukrast.ropeways.registry;

import com.simibubi.create.api.contraption.ContraptionType;
import com.simibubi.create.api.registry.CreateRegistries;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.entity.RopewayContraption;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class RopewaysContraptionTypes {
    private static final DeferredRegister<ContraptionType> REGISTER = DeferredRegister.create(CreateRegistries.CONTRAPTION_TYPE, Ropeways.CONSTANTS.getModId());

    public static final DeferredHolder<ContraptionType, ContraptionType> ROPEWAY = REGISTER.register("ropeway", () -> new ContraptionType(RopewayContraption::new));

    private RopewaysContraptionTypes() {}

    public static void register(IEventBus bus) {
        REGISTER.register(bus);
    }
}
