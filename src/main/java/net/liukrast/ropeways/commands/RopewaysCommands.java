package net.liukrast.ropeways.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.simibubi.create.content.contraptions.AssemblyException;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class RopewaysCommands {
    private static final double PICK_RANGE = 32;

    private RopewaysCommands() {}

    public static void register(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(Ropeways.CONSTANTS.getModId())
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("rebuild")
                        .executes(context -> rebuild(context.getSource(), looked(context.getSource())))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> rebuild(context.getSource(), BlockPosArgument.getLoadedBlockPos(context, "pos")))))
                .then(Commands.literal("clear")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> clear(context.getSource(), BlockPosArgument.getLoadedBlockPos(context, "pos")))))
                .then(Commands.literal("populate")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(amount("count", IntegerArgumentType.integer(1), true))
                                .then(amount("spacing", DoubleArgumentType.doubleArg(1), false)))));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> amount(String name, ArgumentType<?> type, boolean count) {
        return Commands.literal(name).then(Commands.argument("value", type)
                .executes(context -> populate(context, count, null))
                .then(Commands.argument("model", BlockPosArgument.blockPos())
                        .executes(context -> populate(context, count, BlockPosArgument.getLoadedBlockPos(context, "model")))));
    }

    private static CommandSyntaxException error(String key, Object... args) {
        return new SimpleCommandExceptionType(Ropeways.CONSTANTS.translatable(key, args)).create();
    }

    private static BlockPos looked(CommandSourceStack source) throws CommandSyntaxException {
        Entity entity = source.getEntityOrException();
        HitResult hit = entity.pick(PICK_RANGE, 0, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) throw error("command.no_wheel");
        return block.getBlockPos();
    }

    private static BlockPos wheel(ServerLevel level, BlockPos pos) throws CommandSyntaxException {
        BlockPos wheel = RopeConnectionHandler.wheelAt(level, pos);
        if (wheel == null) throw error("command.no_wheel");
        return wheel;
    }

    private static int rebuild(CommandSourceStack source, BlockPos pos) throws CommandSyntaxException {
        ServerLevel level = source.getLevel();
        BlockPos wheel = wheel(level, pos);
        RopewaySavedData data = RopewaySavedData.get(level);
        data.forgetFailedForm(wheel);
        List<RopeNode> nodes = RopewaySavedData.collectLoop(level, wheel);
        if (nodes == null) throw error("command.rebuild.open");
        RopeCircuit circuit = data.circuitAt(wheel);
        if (circuit != null) {
            if (!data.refreshNode(level, wheel)) throw error("command.rebuild.no_room");
        } else {
            circuit = data.tryForm(level, wheel);
            if (circuit == null) throw error("command.rebuild.invalid");
        }
        int wheels = circuit.nodes().size();
        int length = Mth.floor(circuit.path().length());
        source.sendSuccess(() -> Ropeways.CONSTANTS.translatable("command.rebuild.success", wheels, length), true);
        return wheels;
    }

    private static int populate(CommandContext<CommandSourceStack> context, boolean byCount, @Nullable BlockPos modelPos) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        RopewaySavedData data = RopewaySavedData.get(level);
        RopeCircuit circuit = data.circuitAt(wheel(level, BlockPosArgument.getLoadedBlockPos(context, "pos")));
        if (circuit == null) throw error("command.no_circuit");
        if (circuit.linkedTo() != null && data.circuit(circuit.linkedTo()) != null) circuit = data.circuit(circuit.linkedTo());
        assert circuit != null;

        RopewayContraptionEntity model = modelPos == null ? existingModel(level, circuit) : assembleModel(level, circuit, modelPos);
        int total = byCount
                ? IntegerArgumentType.getInteger(context, "value")
                : Math.max(1, Mth.floor(circuit.path().length() / DoubleArgumentType.getDouble(context, "value")));

        List<RopeCircuit> circuits = new ArrayList<>();
        double[] start = new double[model.getRopeAttachments().size()];
        double half = 0;
        for (int i = 0; i < start.length; i++) {
            RopeCircuit attached = data.circuit(model.getRopeAttachments().get(i).circuit());
            RopeCircuit.Carrier carrier = attached == null ? null : attached.carrier(model.getUUID());
            if (carrier == null) throw error("command.populate.no_model");
            circuits.add(attached);
            start[i] = attached.uOf(carrier);
            half = Math.max(half, carrier.halfLength());
        }

        List<RopewayContraptionEntity> copies = new ArrayList<>();
        for (int k = 1; k < total; k++) {
            double[] u = new double[start.length];
            for (int i = 0; i < u.length; i++) u[i] = frac(start[i] + (double) k / total);
            for (int i = 0; i < u.length; i++) {
                Component problem = circuits.get(i).checkPlacement(u[i], half);
                if (problem == null) continue;
                rollback(circuits, copies);
                throw new SimpleCommandExceptionType(Ropeways.CONSTANTS.translatable("command.populate.too_many", total, problem)).create();
            }
            RopewayContraptionEntity copy = model.copy(u);
            for (int i = 0; i < u.length; i++) circuits.get(i).addCarrier(copy.getUUID(), u[i], half);
            copies.add(copy);
        }

        for (RopewayContraptionEntity copy : copies) RopewayContraptionEntity.place(level, copy);
        data.spreadEvenly(circuit);
        source.sendSuccess(() -> Ropeways.CONSTANTS.translatable("command.populate.success", total), true);
        return total;
    }

    private static int clear(CommandSourceStack source, BlockPos pos) throws CommandSyntaxException {
        ServerLevel level = source.getLevel();
        RopewaySavedData data = RopewaySavedData.get(level);
        RopeCircuit circuit = data.circuitAt(wheel(level, pos));
        if (circuit == null) throw error("command.no_circuit");
        if (circuit.linkedTo() != null && data.circuit(circuit.linkedTo()) != null) circuit = data.circuit(circuit.linkedTo());
        int removed = data.clear(level, Objects.requireNonNull(circuit));
        source.sendSuccess(() -> Ropeways.CONSTANTS.translatable("command.clear.success", removed), true);
        return removed;
    }

    private static void rollback(List<RopeCircuit> circuits, List<RopewayContraptionEntity> copies) {
        for (RopewayContraptionEntity copy : copies)
            for (RopeCircuit circuit : circuits) circuit.removeCarrier(copy.getUUID());
    }

    private static RopewayContraptionEntity existingModel(ServerLevel level, RopeCircuit circuit) throws CommandSyntaxException {
        if (circuit.carriers().size() != 1) throw error(circuit.carriers().isEmpty() ? "command.populate.no_model" : "command.populate.not_empty");
        UUID id = circuit.carriers().keySet().iterator().next();
        if (!(level.getEntity(id) instanceof RopewayContraptionEntity model)) throw error("command.populate.no_model");
        return model;
    }

    private static RopewayContraptionEntity assembleModel(ServerLevel level, RopeCircuit circuit, BlockPos pos) throws CommandSyntaxException {
        if (!circuit.carriers().isEmpty()) throw error("command.populate.not_empty");
        if (!(level.getBlockState(pos).getBlock() instanceof CableGripBlock)) throw error("command.populate.not_a_grip");
        try {
            CableGripBlockEntity.Assembly assembly = CableGripBlockEntity.prepare(level, pos);
            if (assembly == null) throw error("command.populate.not_a_grip");
            if (assembly.plan().primary() != circuit) throw error("command.populate.other_circuit");
            return CableGripBlockEntity.spawn(level, pos, assembly);
        } catch (AssemblyException e) {
            throw new SimpleCommandExceptionType(e.component).create();
        }
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }
}
