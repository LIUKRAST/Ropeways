package net.liukrast.ropeways.network.protocol;

import com.simibubi.create.AllSoundEvents;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.liukrast.ropeways.world.level.block.entity.SheaveCurveBehaviour;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurve;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

public record VirtualSheaveActionPayload(BlockPos controller, BlockPos partner, int index, Action action) implements CustomPacketPayload {
    public enum Action {
        BREAK, DISMANTLE, RESIZE
    }

    public static final Type<VirtualSheaveActionPayload> TYPE = new Type<>(Ropeways.CONSTANTS.id("virtual_sheave_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VirtualSheaveActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, VirtualSheaveActionPayload::controller,
            BlockPos.STREAM_CODEC, VirtualSheaveActionPayload::partner,
            ByteBufCodecs.VAR_INT, VirtualSheaveActionPayload::index,
            ByteBufCodecs.idMapper(i -> Action.values()[i], Action::ordinal), VirtualSheaveActionPayload::action,
            VirtualSheaveActionPayload::new);

    private static final double REACH_MARGIN = 3;

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(VirtualSheaveActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
        if (!player.isAlive() || player.isSpectator()) return;
        SheaveCurveBehaviour curves = SheaveCurveBehaviour.get(level, payload.controller);
        SheaveCurve.Shape shape = curves == null ? null : curves.owned().get(payload.partner);
        if (shape == null || payload.index < 0 || payload.index >= shape.centers().size()) return;
        Vec3 center = shape.centers().get(payload.index);
        double reach = player.blockInteractionRange() + REACH_MARGIN;
        if (player.getEyePosition().distanceToSqr(center) > reach * reach) return;
        RopeLinkBehaviour link = RopeLinkBehaviour.get(level, payload.controller);
        if (link == null) return;

        if (payload.action == Action.RESIZE) {
            RopeConnectionHandler.cycleSize(level, link, player);
            return;
        }
        if (!player.mayBuild()) return;

        BlockPos hit = BlockPos.containing(center);
        Consumer<ItemStack> sink;
        if (player.isCreative()) sink = stack -> {};
        else if (payload.action == Action.DISMANTLE) sink = stack -> player.getInventory().placeItemBackInInventory(stack);
        else sink = stack -> Block.popResource(level, hit, stack);

        BlockState state = level.getBlockState(payload.controller);
        if (payload.partner.equals(link.getNext())) link.unlinkNext(sink);
        else if (payload.partner.equals(link.getPrev())) link.unlinkPrev(sink);
        if (curves.owned().containsKey(payload.partner)) SheaveCurveBehaviour.disconnect(level, payload.controller, payload.partner, sink);

        BlockParticleOption particles = new BlockParticleOption(ParticleTypes.BLOCK, state);
        for (Vec3 point : shape.centers())
            level.sendParticles(particles, point.x, point.y, point.z, 12, 0.25, 0.25, 0.25, 0);
        if (payload.action == Action.DISMANTLE) {
            AllSoundEvents.WRENCH_REMOVE.playOnServer(level, hit, 1, level.random.nextFloat() * .5f + .5f);
            return;
        }
        SoundType sound = state.getSoundType(level, payload.controller, player);
        level.playSound(null, hit, sound.getBreakSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8f);
    }
}
