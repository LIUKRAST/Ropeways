package net.liukrast.ropeways.client;

import net.createmod.catnip.outliner.Outliner;
import net.liukrast.ropeways.world.level.block.entity.CableCarPrinterBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

public final class PrinterPreview {
    private static final int FIRST = 0x7AE582;
    private static final int OTHERS = 0x68C5F2;
    private static final int TTL = 3;

    private PrinterPreview() {}

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        if (!(mc.level.getBlockEntity(hit.getBlockPos()) instanceof CableCarPrinterBlockEntity printer)) return;
        List<AABB> boxes = printer.preview();
        for (int i = 0; i < boxes.size(); i++)
            Outliner.getInstance().showAABB(new Slot(printer.getBlockPos().asLong(), i), boxes.get(i), TTL)
                    .colored(i == 0 ? FIRST : OTHERS)
                    .lineWidth(1 / 16f);
    }

    private record Slot(long printer, int index) {}
}
