package net.liukrast.ropeways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.AllItems;
import net.liukrast.ropeways.mixin.MultiPlayerGameModeAccessor;
import net.liukrast.ropeways.network.protocol.VirtualSheaveActionPayload;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SheaveCurveBehaviour;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveFacing;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurve;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Map;

public final class VirtualSheaveInteraction {
    public record Selection(BlockPos controller, BlockPos partner, int index, Vec3 center, float yaw, VoxelShape shape, Vec3 hit) {}

    @Nullable
    public static Selection result;

    private static final float CREATIVE_BREAK_SPEED = 0.125f;

    private static BlockPos breakController;
    private static BlockPos breakPartner;
    private static float breakProgress;
    private static int breakTicks;
    private static int breakTimeout;

    private VirtualSheaveInteraction() {}

    public static float yaw(Vec3 axis) {
        return 180 - (float) Math.toDegrees(Math.atan2(-axis.x, axis.z));
    }

    public static void pick() {
        result = null;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (!(mc.cameraEntity instanceof LocalPlayer player) || level == null) return;

        float partialTicks = mc.getTimer().getGameTimeDeltaPartialTick(true);
        Vec3 origin = player.getEyePosition(partialTicks);
        double reach = player.blockInteractionRange();
        if (mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS)
            reach = Math.min(reach, mc.hitResult.getLocation().distanceTo(origin));
        Vec3 target = origin.add(player.getViewVector(partialTicks).scale(reach));
        double best = reach * reach;

        for (BlockPos pos : SheaveCurveBehaviour.CLIENT_CONTROLLERS.get(level)) {
            SheaveCurveBehaviour curves = SheaveCurveBehaviour.get(level, pos);
            BlockState state = level.getBlockState(pos);
            if (curves == null || !(state.getBlock() instanceof SheaveBlock)) continue;
            VoxelShape shape = SheaveBlock.shape(state.getValue(SheaveBlock.SIZE), SheaveFacing.NORTH);
            for (Map.Entry<BlockPos, SheaveCurve.Shape> entry : curves.owned().entrySet()) {
                SheaveCurve.Shape curve = entry.getValue();
                for (int i = 0; i < curve.centers().size(); i++) {
                    Vec3 center = curve.centers().get(i);
                    if (center.distanceToSqr(origin) > (reach + 2) * (reach + 2)) continue;
                    float yaw = yaw(curve.axes().get(i));
                    BlockHitResult hit = shape.clip(toLocal(origin, center, yaw), toLocal(target, center, yaw), BlockPos.ZERO);
                    if (hit == null) continue;
                    Vec3 world = toWorld(hit.getLocation(), center, yaw);
                    double distance = world.distanceToSqr(origin);
                    if (distance >= best) continue;
                    best = distance;
                    result = new Selection(pos, entry.getKey(), i, center, yaw, shape, world);
                }
            }
        }

        if (result != null && mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS) {
            Vec3 prior = mc.hitResult.getLocation();
            mc.hitResult = BlockHitResult.miss(prior, Direction.UP, BlockPos.containing(prior));
        }
    }

    private static Vec3 toLocal(Vec3 point, Vec3 center, float yaw) {
        Vector3f v = new Vector3f((float) (point.x - center.x), (float) (point.y - center.y), (float) (point.z - center.z));
        Axis.YP.rotationDegrees(-yaw).transform(v);
        return new Vec3(v.x + 0.5, v.y + 0.5, v.z + 0.5);
    }

    private static Vec3 toWorld(Vec3 local, Vec3 center, float yaw) {
        Vector3f v = new Vector3f((float) (local.x - 0.5), (float) (local.y - 0.5), (float) (local.z - 0.5));
        Axis.YP.rotationDegrees(yaw).transform(v);
        return center.add(v.x, v.y, v.z);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) return;
        Selection selection = result;
        if (player.getAbilities().mayBuild && mc.options.keyAttack.isDown() && selection != null && mc.screen == null) {
            if (!selection.controller().equals(breakController) || !selection.partner().equals(breakPartner)) {
                breakProgress = 0;
                breakTicks = 0;
            }
            breakController = selection.controller();
            breakPartner = selection.partner();
            BlockState state = level.getBlockState(breakController);
            if (!(state.getBlock() instanceof SheaveBlock)) {
                reset();
                return;
            }
            if (breakTicks % 4 == 0) {
                SoundType sound = state.getSoundType(level, breakController, player);
                mc.getSoundManager().play(new SimpleSoundInstance(sound.getHitSound(), SoundSource.BLOCKS,
                        (sound.getVolume() + 1) / 8, sound.getPitch() * 0.5f, level.random, BlockPos.containing(selection.hit())));
            }
            breakTicks++;
            breakTimeout = 2;
            breakProgress += player.getAbilities().instabuild ? CREATIVE_BREAK_SPEED : state.getDestroyProgress(player, level, breakController);
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), selection.hit().x, selection.hit().y, selection.hit().z, 0, 0, 0);
            player.swing(InteractionHand.MAIN_HAND);
            if (breakProgress >= 1) {
                PacketDistributor.sendToServer(new VirtualSheaveActionPayload(selection.controller(), selection.partner(), selection.index(), VirtualSheaveActionPayload.Action.BREAK));
                reset();
            }
            return;
        }
        if (breakTimeout > 0 && --breakTimeout == 0) reset();
    }

    private static void reset() {
        breakController = null;
        breakPartner = null;
        breakProgress = 0;
        breakTicks = 0;
        breakTimeout = 0;
    }

    public static int crack(BlockPos controller, BlockPos partner) {
        if (controller.equals(breakController) && partner.equals(breakPartner))
            return stage(breakProgress);
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode == null || !mc.gameMode.isDestroying()) return -1;
        MultiPlayerGameModeAccessor mode = (MultiPlayerGameModeAccessor) mc.gameMode;
        BlockPos destroying = mode.ropeways$destroyBlockPos();
        if (!controller.equals(destroying) && !partner.equals(destroying)) return -1;
        return stage(mode.ropeways$destroyProgress());
    }

    private static int stage(float progress) {
        return Math.min(9, (int) (progress * 10) - 1);
    }

    public static void onClickInput(InputEvent.InteractionKeyMappingTriggered event) {
        Selection selection = result;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (selection == null || player == null || mc.screen != null) return;
        if (event.isAttack()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (!event.isUseItem() || !AllItems.WRENCH.isIn(player.getItemInHand(event.getHand()))) return;
        VirtualSheaveActionPayload.Action action = player.isShiftKeyDown() ? VirtualSheaveActionPayload.Action.DISMANTLE : VirtualSheaveActionPayload.Action.RESIZE;
        PacketDistributor.sendToServer(new VirtualSheaveActionPayload(selection.controller(), selection.partner(), selection.index(), action));
        reset();
        event.setCanceled(true);
        event.setSwingHand(true);
    }

    public static void renderOutline(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        Selection selection = result;
        if (selection == null || mc.options.hideGui || mc.gameMode == null || mc.gameMode.getPlayerMode() == GameType.SPECTATOR) return;
        Vec3 camera = event.getCamera().getPosition();
        PoseStack ms = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        ms.pushPose();
        ms.translate(selection.center().x - camera.x, selection.center().y - camera.y, selection.center().z - camera.z);
        ms.mulPose(Axis.YP.rotationDegrees(selection.yaw()));
        ms.translate(-0.5, -0.5, -0.5);
        drawShape(ms, lines, selection.shape());
        ms.popPose();
        buffers.endBatch(RenderType.lines());
    }

    public static void renderDiagonalOutline(RenderHighlightEvent.Block event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        BlockPos pos = event.getTarget().getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        if (!(state.getBlock() instanceof SheaveBlock)) return;
        SheaveFacing facing = state.getValue(SheaveBlock.FACING);
        boolean free = state.getValue(SheaveBlock.FREE) && mc.level.getBlockEntity(pos) instanceof SheaveBlockEntity;
        if (facing.isVertical() || (!facing.isDiagonal() && !free)) return;
        if (!mc.level.getWorldBorder().isWithinBounds(pos)) return;
        Vec3 camera = event.getCamera().getPosition();
        Vec3 offset = Vec3.ZERO;
        float yaw = facing.yRot();
        if (free && mc.level.getBlockEntity(pos) instanceof SheaveBlockEntity be) {
            offset = be.getOffset();
            yaw = be.yawDegrees();
        }
        PoseStack ms = event.getPoseStack();
        ms.pushPose();
        ms.translate(pos.getX() + offset.x - camera.x, pos.getY() + offset.y - camera.y, pos.getZ() + offset.z - camera.z);
        ms.rotateAround(Axis.YP.rotationDegrees(180 - yaw), 0.5f, 0.5f, 0.5f);
        drawShape(ms, event.getMultiBufferSource().getBuffer(RenderType.lines()), SheaveBlock.shape(state.getValue(SheaveBlock.SIZE), SheaveFacing.NORTH));
        ms.popPose();
        event.setCanceled(true);
    }

    public static void drawShape(PoseStack ms, VertexConsumer lines, VoxelShape shape) {
        PoseStack.Pose pose = ms.last();
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            float dx = (float) (x2 - x1), dy = (float) (y2 - y1), dz = (float) (z2 - z1);
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            dx /= length;
            dy /= length;
            dz /= length;
            lines.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(0, 0, 0, 0.4f).setNormal(pose, dx, dy, dz);
            lines.addVertex(pose, (float) x2, (float) y2, (float) z2).setColor(0, 0, 0, 0.4f).setNormal(pose, dx, dy, dz);
        });
    }

}
