package net.liukrast.ropeways.world.entity;

import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.liukrast.ropeways.world.level.block.CableCarControlsBlock;
import net.liukrast.ropeways.world.level.block.state.properties.ControlsMode;
import net.liukrast.ropeways.world.level.ropeway.ContraptionLinkPulses;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;

public class CableCarControlsMovingInteraction extends MovingInteractionBehaviour {
    @Override
    public boolean handlePlayerInteraction(Player player, InteractionHand activeHand, BlockPos localPos, AbstractContraptionEntity contraptionEntity) {
        StructureBlockInfo info = contraptionEntity.getContraption().getBlocks().get(localPos);
        if (info == null || !(info.state().getBlock() instanceof CableCarControlsBlock)) return false;
        if (!(contraptionEntity.level() instanceof ServerLevel level)) return true;
        BlockPos worldPos = BlockPos.containing(contraptionEntity.toGlobalVector(Vec3.atCenterOf(localPos), 1));
        BlockState state = info.state();
        boolean powered = state.getValue(CableCarControlsBlock.POWERED);
        ControlsMode mode = ControlsMode.of(info.nbt());
        if (mode == ControlsMode.LEVER) {
            setContraptionBlockData(contraptionEntity, localPos, new StructureBlockInfo(info.pos(), state.setValue(CableCarControlsBlock.POWERED, !powered), info.nbt()));
            if (!powered) ContraptionLinkPulses.hold(level, contraptionEntity, localPos, worldPos, info.nbt());
            CableCarControlsBlock.playClick(level, worldPos, !powered, mode);
            return true;
        }
        ContraptionLinkPulses.press(level, contraptionEntity, localPos, worldPos, info.nbt());
        if (!powered) {
            setContraptionBlockData(contraptionEntity, localPos, new StructureBlockInfo(info.pos(), state.setValue(CableCarControlsBlock.POWERED, true), info.nbt()));
            CableCarControlsBlock.playClick(level, worldPos, true, mode);
        }
        return true;
    }
}
