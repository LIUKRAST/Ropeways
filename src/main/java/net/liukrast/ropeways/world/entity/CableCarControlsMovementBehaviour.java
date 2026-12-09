package net.liukrast.ropeways.world.entity;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import net.liukrast.ropeways.world.level.block.CableCarControlsBlock;
import net.liukrast.ropeways.world.level.block.state.properties.ControlsMode;
import net.liukrast.ropeways.world.level.ropeway.ContraptionLinkPulses;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

public class CableCarControlsMovementBehaviour implements MovementBehaviour {
    @Override
    public void tick(MovementContext context) {
        if (!(context.world instanceof ServerLevel level) || context.contraption == null || context.contraption.entity == null) return;
        StructureBlockInfo info = context.contraption.getBlocks().get(context.localPos);
        if (info == null || !(info.state().getBlock() instanceof CableCarControlsBlock) || !info.state().getValue(CableCarControlsBlock.POWERED)) return;
        if (ControlsMode.of(info.nbt()) != ControlsMode.LEVER) return;
        ContraptionLinkPulses.hold(level, context.contraption.entity, context.localPos, BlockPos.containing(context.position), info.nbt());
    }
}
