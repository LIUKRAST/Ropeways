package net.liukrast.ropeways.client;

import net.createmod.catnip.outliner.Outliner;
import net.liukrast.ropeways.world.level.block.entity.CableCarDepotBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

public final class DepotPreview {
    private static final int FIRST = 0x7AE582;
    private static final int OTHERS = 0x68C5F2;
    private static final int TTL = 3;

    private DepotPreview() {}

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        if (!(mc.level.getBlockEntity(hit.getBlockPos()) instanceof CableCarDepotBlockEntity depot)) return;
        List<AABB> boxes = depot.preview();
        for (int i = 0; i < boxes.size(); i++)
            Outliner.getInstance().showAABB(new Slot(depot.getBlockPos().asLong(), i), boxes.get(i), TTL)
                    .colored(i == 0 ? FIRST : OTHERS)
                    .lineWidth(1 / 16f);
    }

    private record Slot(long depot, int index) {}
}
