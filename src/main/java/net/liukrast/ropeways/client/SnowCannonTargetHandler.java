package net.liukrast.ropeways.client;

import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.outliner.Outliner;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.network.protocol.SnowCannonTargetPayload;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonTurretBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

@OnlyIn(Dist.CLIENT)
public final class SnowCannonTargetHandler {
    private static final String TARGET = "ropeways_snow_cannon_target";
    private static final String PLACEMENT = "ropeways_snow_cannon_placement";
    private static final int SELECTED = 0xffcb74;
    private static final int VALID = 0x9ede73;
    private static final int INVALID = 0xff7171;
    private static final int TICKS_PER_DOT = 3;

    private static @Nullable BlockPos selection;
    private static @Nullable ItemStack heldItem;

    private SnowCannonTargetHandler() {}

    private static boolean isTurret(BlockState state) {
        return state.is(RopewaysBlocks.SNOW_CANNON_TURRET.get());
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (heldItem == null || !event.getLevel().isClientSide) return;
        Player player = event.getEntity();
        if (player.isSpectator()) return;
        BlockPos pos = event.getPos();
        boolean turret = isTurret(event.getLevel().getBlockState(pos));
        if (player.isShiftKeyDown()) {
            if (turret) return;
            selection = pos;
            player.displayClientMessage(Ropeways.CONSTANTS.translatable("snow_cannon.target_set").withStyle(ChatFormatting.GOLD), true);
        } else if (turret) {
            flush(pos);
        } else return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (heldItem == null || !event.getLevel().isClientSide || !event.getEntity().isShiftKeyDown()) return;
        if (!event.getPos().equals(selection)) return;
        selection = null;
        event.setCanceled(true);
    }

    public static void flush(BlockPos cannon) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        if (selection == null) {
            player.displayClientMessage(Ropeways.CONSTANTS.translatable("snow_cannon.no_target"), true);
        } else if (!SnowCannonTurretBlockEntity.inRange(cannon, selection)) {
            player.displayClientMessage(Ropeways.CONSTANTS.translatable("snow_cannon.out_of_range").withStyle(ChatFormatting.RED), true);
        } else {
            PacketDistributor.sendToServer(new SnowCannonTargetPayload(cannon, selection));
            player.displayClientMessage(Ropeways.CONSTANTS.translatable("snow_cannon.targeting", selection.getX(), selection.getY(), selection.getZ()).withStyle(ChatFormatting.GREEN), true);
        }
        selection = null;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) return;
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(RopewaysBlocks.SNOW_CANNON_TURRET.get().asItem())) {
            heldItem = null;
            selection = null;
            return;
        }
        if (stack != heldItem) {
            heldItem = stack;
            selection = null;
        }
        if (selection == null) return;
        VoxelShape shape = level.getBlockState(selection).getShape(level, selection);
        Outliner.getInstance().showAABB(TARGET, (shape.isEmpty() ? new AABB(BlockPos.ZERO) : shape.bounds()).move(selection))
                .colored(SELECTED)
                .lineWidth(1 / 16f);

        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS) return;
        BlockPos cannon = isTurret(level.getBlockState(hit.getBlockPos())) ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
        boolean valid = SnowCannonTurretBlockEntity.inRange(cannon, selection);
        int color = valid ? VALID : INVALID;
        Outliner.getInstance().showAABB(PLACEMENT, new AABB(cannon))
                .colored(color)
                .lineWidth(1 / 16f);
        drawArc(level, cannon, selection, color);
    }

    private static void drawArc(ClientLevel level, BlockPos cannon, BlockPos target, int color) {
        Vec3 muzzle = SnowCannonTurretBlockEntity.muzzle(cannon, target);
        Vec3 landing = SnowCannonTurretBlockEntity.landing(target);
        Vec3 velocity = SnowCannonTurretBlockEntity.solve(muzzle, landing);
        if (velocity == null) return;
        double horizontal = velocity.horizontalDistance();
        if (horizontal < 1e-6) return;
        double flight = muzzle.subtract(landing).horizontalDistance() / horizontal;
        int dots = (int) (flight / TICKS_PER_DOT) + 1;
        double spacing = flight / dots;
        double offset = (AnimationTickHolder.getRenderTime() / TICKS_PER_DOT) % spacing;
        DustParticleOptions dust = new DustParticleOptions(new Vector3f((color >> 16 & 0xFF) / 255f, (color >> 8 & 0xFF) / 255f, (color & 0xFF) / 255f), 1);
        for (int i = 0; i < dots; i++) {
            Vec3 pos = SnowCannonBlockEntity.positionAt(muzzle, velocity, offset + i * spacing);
            level.addParticle(dust, pos.x, pos.y, pos.z, 0, 0, 0);
        }
    }
}
