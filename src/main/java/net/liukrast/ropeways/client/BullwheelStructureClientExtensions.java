package net.liukrast.ropeways.client;

import com.simibubi.create.foundation.block.render.MultiPosDestructionHandler;
import net.liukrast.ropeways.world.level.block.BullwheelStructuralBlock;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

public class BullwheelStructureClientExtensions implements IClientBlockExtensions, MultiPosDestructionHandler {
    @Override
    public boolean addDestroyEffects(BlockState state, Level level, BlockPos pos, ParticleEngine manager) {
        return true;
    }

    @Override
    public boolean addHitEffects(BlockState state, Level level, HitResult target, ParticleEngine manager) {
        if (!(target instanceof BlockHitResult hit) || !(state.getBlock() instanceof BullwheelStructuralBlock block))
            return IClientBlockExtensions.super.addHitEffects(state, level, target, manager);
        if (block.stillValid(level, hit.getBlockPos(), state, false))
            manager.crack(BullwheelStructuralBlock.getMaster(level, hit.getBlockPos(), state), hit.getDirection());
        return true;
    }

    @Override
    @Nullable
    public Set<BlockPos> getExtraPositions(ClientLevel level, BlockPos pos, BlockState state, int progress) {
        if (!(state.getBlock() instanceof BullwheelStructuralBlock block) || !block.stillValid(level, pos, state, false)) return null;
        Set<BlockPos> set = new HashSet<>();
        set.add(BullwheelStructuralBlock.getMaster(level, pos, state));
        return set;
    }
}
