package net.liukrast.ropeways.registry;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.client.renderer.blockentity.BullwheelRenderer;
import net.liukrast.ropeways.client.renderer.blockentity.CableGripRenderer;
import net.liukrast.ropeways.client.renderer.blockentity.SheaveRenderer;
import net.liukrast.ropeways.world.level.block.entity.BullwheelBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.CableCarControlsBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@SuppressWarnings("DataFlowIssue")
public class RopewaysBlockEntityTypes {
    private static final DeferredRegister<BlockEntityType<?>> REGISTER = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, Ropeways.CONSTANTS.getModId());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SheaveBlockEntity>> SHEAVE = REGISTER.register("sheave", () -> BlockEntityType.Builder.of(SheaveBlockEntity::new, RopewaysBlocks.SHEAVE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BullwheelBlockEntity>> BULLWHEEL = REGISTER.register("bullwheel", () -> BlockEntityType.Builder.of(BullwheelBlockEntity::new, RopewaysBlocks.BULLWHEELS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CableGripBlockEntity>> CABLE_GRIP = REGISTER.register("cable_grip", () -> BlockEntityType.Builder.of(CableGripBlockEntity::new, RopewaysBlocks.CABLE_GRIPS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CableCarControlsBlockEntity>> CABLE_CAR_CONTROLS = REGISTER.register("cable_car_controls", () -> BlockEntityType.Builder.of(CableCarControlsBlockEntity::new, RopewaysBlocks.CABLE_CAR_CONTROLS.get()).build(null));

    private RopewaysBlockEntityTypes() {}

    public static void register(IEventBus bus) {
        REGISTER.register(bus);
    }

    @OnlyIn(Dist.CLIENT)
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SHEAVE.get(), SheaveRenderer::new);
        event.registerBlockEntityRenderer(BULLWHEEL.get(), BullwheelRenderer::new);
        event.registerBlockEntityRenderer(CABLE_GRIP.get(), CableGripRenderer::new);
    }
}
