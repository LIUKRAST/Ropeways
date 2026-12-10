package net.liukrast.ropeways.registry;

import net.liukrast.ropeways.Ropeways;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Map;

public class RopewaysCreativeModeTabs {
    private static final DeferredRegister<CreativeModeTab> REGISTER = DeferredRegister.create(BuiltInRegistries.CREATIVE_MODE_TAB, Ropeways.CONSTANTS.getModId());

    static {
        REGISTER.register("main_tab", () -> Ropeways.CONSTANTS.createMainTab(RopewaysBlocks.SHEAVE::toStack)
                .displayItems((pars, out) -> {
                    dyed(out, RopewaysBlocks.BULLWHEELS, DyeColor.WHITE);
                    out.accept(RopewaysBlocks.SHEAVE.get());
                    dyed(out, RopewaysBlocks.CABLE_GRIPS, DyeColor.WHITE);
                    dyed(out, RopewaysBlocks.IRON_SEATS, DyeColor.RED);
                    dyed(out, RopewaysBlocks.PISTE_MARKERS, DyeColor.RED);
                    out.accept(RopewaysBlocks.CABLE_CAR_CONTROLS.get());
                    out.accept(RopewaysBlocks.CABLE_CAR_PRINTER.get());
                    out.accept(RopewaysBlocks.SNOW_GROOMER.get());
                    out.accept(RopewaysBlocks.SNOW_CANNON.get());
                    out.accept(RopewaysBlocks.SNOW_CANNON_TURRET.get());
                    out.accept(RopewaysItems.CABLE.get());
                })
                .build());
    }

    private static void dyed(CreativeModeTab.Output out, Map<DyeColor, ? extends DeferredBlock<?>> blocks, DyeColor shown) {
        for (DyeColor color : DyeColor.values())
            out.accept(new ItemStack(blocks.get(color)), color == shown
                    ? CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS
                    : CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY);
    }

    private RopewaysCreativeModeTabs() {}

    public static void register(IEventBus bus) {
        REGISTER.register(bus);
    }
}
