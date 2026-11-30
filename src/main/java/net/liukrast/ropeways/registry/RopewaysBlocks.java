package net.liukrast.ropeways.registry;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.level.block.BullwheelBlock;
import net.liukrast.ropeways.world.level.block.BullwheelStructuralBlock;
import net.liukrast.ropeways.world.level.block.RopeGripBlock;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class RopewaysBlocks {
    private static final DeferredRegister.Blocks REGISTER = DeferredRegister.createBlocks(Ropeways.CONSTANTS.getModId());
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Ropeways.CONSTANTS.getModId());

    public static final DeferredBlock<SheaveBlock> SHEAVE = REGISTER.register("sheave", () -> new SheaveBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));
    public static final DeferredBlock<BullwheelBlock> BULLWHEEL = REGISTER.register("bullwheel", () -> new BullwheelBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_SPRUCE_WOOD).noOcclusion()));
    public static final DeferredBlock<BullwheelStructuralBlock> BULLWHEEL_STRUCTURE = REGISTER.register("bullwheel_structure", () -> new BullwheelStructuralBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_SPRUCE_WOOD).noOcclusion().noLootTable()));
    public static final DeferredBlock<RopeGripBlock> ROPE_GRIP = REGISTER.register("rope_grip", () -> new RopeGripBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));

    static {
        ITEMS.register("sheave", () -> new BlockItem(SHEAVE.get(), new Item.Properties()));
        ITEMS.register("bullwheel", () -> new BlockItem(BULLWHEEL.get(), new Item.Properties()));
        ITEMS.register("rope_grip", () -> new BlockItem(ROPE_GRIP.get(), new Item.Properties()));
    }

    private RopewaysBlocks() {}

    public static void register(IEventBus bus) {
        REGISTER.register(bus);
        ITEMS.register(bus);
    }
}
