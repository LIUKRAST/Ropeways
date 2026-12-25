package net.liukrast.ropeways.registry;

import net.liukrast.ropeways.Ropeways;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Map;
import java.util.function.BiConsumer;

public class RopewaysCreativeModeTabs {
    private static final DeferredRegister<CreativeModeTab> REGISTER = DeferredRegister.create(BuiltInRegistries.CREATIVE_MODE_TAB, Ropeways.CONSTANTS.getModId());

    static {
        REGISTER.register("main_tab", () -> Ropeways.CONSTANTS.createMainTab(RopewaysBlocks.SHEAVE::toStack)
                .displayItems((pars, out) -> forEachEntry((item, shown) -> out.accept(new ItemStack(item.get()), shown
                        ? CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS
                        : CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY)))
                .build());
    }

    public static void forEachEntry(BiConsumer<DeferredHolder<?, ? extends ItemLike>, Boolean> out) {
        dyed(out, RopewaysBlocks.BULLWHEELS, DyeColor.WHITE);
        out.accept(RopewaysBlocks.SHEAVE, true);
        dyed(out, RopewaysBlocks.CABLE_GRIPS, DyeColor.WHITE);
        dyed(out, RopewaysBlocks.IRON_SEATS, DyeColor.RED);
        dyed(out, RopewaysBlocks.PISTE_MARKERS, DyeColor.RED);
        out.accept(RopewaysBlocks.CABLE_CAR_CONTROLS, true);
        out.accept(RopewaysBlocks.CABLE_CAR_PRINTER, true);
        out.accept(RopewaysBlocks.CABLE_OBSERVER, true);
        out.accept(RopewaysBlocks.CABLE_SIGNAL_LINK, true);
        out.accept(RopewaysBlocks.CABLE_SWITCH, true);
        out.accept(RopewaysBlocks.TRANSFER_WHEEL, true);
        out.accept(RopewaysBlocks.SNOW_GROOMER, true);
        out.accept(RopewaysBlocks.SNOW_CANNON, true);
        out.accept(RopewaysBlocks.SNOW_CANNON_TURRET, true);
        out.accept(RopewaysItems.CABLE, true);
    }

    private static void dyed(BiConsumer<DeferredHolder<?, ? extends ItemLike>, Boolean> out, Map<DyeColor, ? extends DeferredBlock<?>> blocks, DyeColor shown) {
        for (DyeColor color : DyeColor.values()) out.accept(blocks.get(color), color == shown);
    }

    private RopewaysCreativeModeTabs() {}

    public static void register(IEventBus bus) {
        if (!ModList.get().isLoaded("aeronautics")) REGISTER.register(bus);
    }
}
