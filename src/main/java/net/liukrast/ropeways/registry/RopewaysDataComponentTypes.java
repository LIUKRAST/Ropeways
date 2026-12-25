package net.liukrast.ropeways.registry;

import net.liukrast.ropeways.Ropeways;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class RopewaysDataComponentTypes {
    private static final DeferredRegister<DataComponentType<?>> REGISTER = DeferredRegister.create(BuiltInRegistries.DATA_COMPONENT_TYPE, Ropeways.CONSTANTS.getModId());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> ROPE_CONNECTING_FROM = REGISTER.register("cable_connecting_from", () -> DataComponentType.<BlockPos>builder()
            .persistent(BlockPos.CODEC)
            .networkSynchronized(BlockPos.STREAM_CODEC)
            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> TRANSFER_RAIL_FROM = REGISTER.register("transfer_rail_from", () -> DataComponentType.<BlockPos>builder()
            .persistent(BlockPos.CODEC)
            .networkSynchronized(BlockPos.STREAM_CODEC)
            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> SHEAVE_CURVE_FROM = REGISTER.register("sheave_curve_from", () -> DataComponentType.<BlockPos>builder()
            .persistent(BlockPos.CODEC)
            .networkSynchronized(BlockPos.STREAM_CODEC)
            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> SHEAVE_SUPPORT_FROM = REGISTER.register("sheave_support_from", () -> DataComponentType.<BlockPos>builder()
            .persistent(BlockPos.CODEC)
            .networkSynchronized(BlockPos.STREAM_CODEC)
            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PISTE_MARKER_NUMBER = REGISTER.register("piste_marker_number", () -> DataComponentType.<Integer>builder()
            .persistent(Codec.intRange(0, 99))
            .networkSynchronized(ByteBufCodecs.VAR_INT)
            .build());

    private RopewaysDataComponentTypes() {}

    public static void register(IEventBus bus) {
        REGISTER.register(bus);
    }
}
