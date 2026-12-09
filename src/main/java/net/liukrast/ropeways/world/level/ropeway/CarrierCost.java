package net.liukrast.ropeways.world.level.ropeway;

import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class CarrierCost {
    private CarrierCost() {}

    public static List<StackRequirement> of(Contraption contraption) {
        List<StackRequirement> merged = new ArrayList<>();
        for (StructureBlockInfo info : contraption.getBlocks().values()) {
            ItemRequirement requirement = ItemRequirement.of(info.state(), null);
            if (requirement.isInvalid()) continue;
            for (StackRequirement stack : requirement.getRequiredItems())
                if (stack.usage == ItemRequirement.ItemUseType.CONSUME && !stack.stack.isEmpty()) merge(merged, stack);
        }
        return merged;
    }

    private static void merge(List<StackRequirement> merged, StackRequirement next) {
        for (int i = 0; i < merged.size(); i++) {
            Merged existing = (Merged) merged.get(i);
            if (existing.rule.getClass() != next.getClass() || !ItemStack.isSameItemSameComponents(existing.stack, next.stack)) continue;
            merged.set(i, new Merged(existing.stack.copyWithCount(existing.stack.getCount() + next.stack.getCount()), existing.rule));
            return;
        }
        merged.add(new Merged(next.stack.copy(), next));
    }

    private static final class Merged extends StackRequirement {
        private final StackRequirement rule;

        private Merged(ItemStack stack, StackRequirement rule) {
            super(stack, rule.usage);
            this.rule = rule;
        }

        @Override
        public boolean matches(ItemStack other) {
            return rule.matches(other);
        }
    }

    public static List<ItemStack> refund(Contraption contraption) {
        List<ItemStack> items = new ArrayList<>();
        for (StackRequirement requirement : of(contraption)) split(items, requirement.stack);
        IItemHandlerModifiable storage = contraption.getStorage().getAllItems();
        for (int slot = 0; slot < storage.getSlots(); slot++) {
            ItemStack stack = storage.getStackInSlot(slot);
            if (!stack.isEmpty()) items.add(stack.copy());
        }
        return items;
    }

    private static void split(List<ItemStack> out, ItemStack stack) {
        int left = stack.getCount();
        int max = Math.max(1, stack.getMaxStackSize());
        while (left > 0) {
            int count = Math.min(left, max);
            out.add(stack.copyWithCount(count));
            left -= count;
        }
    }

    public static List<IItemHandler> inventories(Level level, BlockPos pos) {
        List<IItemHandler> handlers = new ArrayList<>();
        for (Direction direction : Direction.values()) {
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.relative(direction), direction.getOpposite());
            if (handler != null && !handlers.contains(handler)) handlers.add(handler);
        }
        return handlers;
    }

    public static List<ItemStack> missing(List<IItemHandler> handlers, List<StackRequirement> cost) {
        return plan(handlers, cost, null);
    }

    public static boolean take(List<IItemHandler> handlers, List<StackRequirement> cost) {
        List<Extraction> extractions = new ArrayList<>();
        if (!plan(handlers, cost, extractions).isEmpty()) return false;
        for (Extraction extraction : extractions) extraction.handler.extractItem(extraction.slot, extraction.count, false);
        return true;
    }

    public static void give(Level level, BlockPos pos, List<IItemHandler> handlers, List<ItemStack> items) {
        for (ItemStack stack : items) {
            ItemStack left = stack;
            for (IItemHandler handler : handlers) {
                left = ItemHandlerHelper.insertItemStacked(handler, left, false);
                if (left.isEmpty()) break;
            }
            if (!left.isEmpty()) Block.popResource(level, pos.above(), left);
        }
    }

    private record Extraction(IItemHandler handler, int slot, int count) {}

    private static List<ItemStack> plan(List<IItemHandler> handlers, List<StackRequirement> cost, List<Extraction> extractions) {
        Map<IItemHandler, int[]> reserved = new IdentityHashMap<>();
        for (IItemHandler handler : handlers) reserved.put(handler, new int[handler.getSlots()]);
        List<ItemStack> missing = new ArrayList<>();
        for (StackRequirement requirement : cost) {
            int need = requirement.stack.getCount();
            for (IItemHandler handler : handlers) {
                int[] used = reserved.get(handler);
                for (int slot = 0; slot < used.length && need > 0; slot++) {
                    ItemStack stack = handler.getStackInSlot(slot);
                    if (stack.isEmpty() || !requirement.matches(stack)) continue;
                    int available = Math.min(stack.getCount() - used[slot], handler.extractItem(slot, stack.getCount(), true).getCount() - used[slot]);
                    if (available <= 0) continue;
                    int count = Math.min(need, available);
                    used[slot] += count;
                    need -= count;
                    if (extractions != null) extractions.add(new Extraction(handler, slot, count));
                }
                if (need <= 0) break;
            }
            if (need > 0) missing.add(requirement.stack.copyWithCount(need));
        }
        return missing;
    }
}
