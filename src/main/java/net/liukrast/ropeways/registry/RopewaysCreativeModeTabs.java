package net.liukrast.ropeways.registry;

import net.liukrast.ropeways.Ropeways;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public class RopewaysCreativeModeTabs {
    private static final DeferredRegister<CreativeModeTab> REGISTER = DeferredRegister.create(BuiltInRegistries.CREATIVE_MODE_TAB, Ropeways.CONSTANTS.getModId());

    static {
        REGISTER.register("main_tab", () -> Ropeways.CONSTANTS.createMainTab(() -> new ItemStack(RopewaysBlocks.BULLWHEEL.get()))
                .displayItems((pars, out) -> {
                    out.accept(RopewaysBlocks.BULLWHEEL.get());
                    out.accept(RopewaysBlocks.SHEAVE.get());
                    out.accept(RopewaysBlocks.ROPE_GRIP.get());
                    out.accept(RopewaysItems.ROPE.get());
                })
                .build());
    }

    private RopewaysCreativeModeTabs() {}

    public static void register(IEventBus bus) {
        REGISTER.register(bus);
    }
}
