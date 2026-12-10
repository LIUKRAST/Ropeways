package net.liukrast.ropeways.world.level.block.entity;

import com.google.common.collect.ImmutableList;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.createmod.catnip.math.VecHelper;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity.Attachment;
import net.liukrast.ropeways.world.level.ropeway.CarrierCost;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopePath;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.liukrast.ropeways.world.level.block.CableCarPrinterBlock;
import net.liukrast.ropeways.world.level.ropeway.PrinterPlacement;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class CableCarPrinterBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final double REACH = 16;
    private static final int INTERVAL = 20;
    private static final double WINDOW = 2;
    private static final int UNKNOWN_CAPACITY = 64;
    private static final int LIMIT = 512;
    private static final int MAX_PREVIEW = 256;
    private static final int MISSING_LINES = 6;

    public enum Status { NOT_ALIGNED, NO_MODEL, NO_SECOND_CABLE, MISSING, MAKING_ROOM, READY, PHYSICS }

    public ScrollValueBehaviour target;
    private static final ParticleOptions SAVED_PARTICLE = new DustParticleOptions(new Vector3f(0.62f, 0.3f, 0.95f), 1.2f);
    @Nullable private CompoundTag template;
    private boolean templateClean;
    @Nullable private UUID reserved;
    private double[] offsets = new double[0];
    private double halfLength;
    private AABB localBounds = new AABB(BlockPos.ZERO);
    private Vec3 localClamp = Vec3.ZERO;
    private float initialHeading;
    @Nullable private List<StackRequirement> cost;
    private int capacity;
    private int onLine;
    private Status status = Status.NOT_ALIGNED;
    @Nullable private BlockPos attachedTo;
    private List<ItemStack> missing = List.of();
    private List<AABB> preview = List.of();
    private boolean previewDirty = true;
    private int timer;
    private boolean settled;
    @Nullable private UUID line;
    private double lineS;

    public CableCarPrinterBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.CABLE_CAR_PRINTER.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        target = new ScrollValueBehaviour(Ropeways.CONSTANTS.translatable("cable_car_printer.count"), this,
                new CenteredSideValueBoxTransform((state, direction) -> direction.getAxis() != state.getValue(CableCarPrinterBlock.AXIS))) {
            @Override
            public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
                return new ValueSettingsBoard(Ropeways.CONSTANTS.translatable("cable_car_printer.count"), boardMax(), 10, ImmutableList.of(Ropeways.CONSTANTS.translatable("cable_car_printer.cable_cars")),
                        new ValueSettingsFormatter(v -> Component.literal(String.valueOf(v.value()))));
            }

            @Override
            public void setValueSettings(Player player, ValueSettings valueSetting, boolean ctrlDown) {
                int next = Mth.clamp(valueSetting.value(), 0, boardMax());
                if (next == value) return;
                setValue(next);
                playFeedbackSound(this);
            }

            @Override
            public ValueSettings getValueSettings() {
                return new ValueSettings(0, value);
            }
        };
        target.between(0, LIMIT);
        target.setValue(1);
        target.withCallback(v -> previewDirty = true);
        behaviours.add(target);
    }

    private int boardMax() {
        return capacity > 0 ? Math.min(capacity, LIMIT) : UNKNOWN_CAPACITY;
    }

    private Component valueLabel() {
        return switch (status) {
            case NOT_ALIGNED -> Ropeways.CONSTANTS.translatable("cable_car_printer.warning.not_aligned").withStyle(ChatFormatting.RED);
            case NO_MODEL -> Ropeways.CONSTANTS.translatable("cable_car_printer.warning.no_model").withStyle(ChatFormatting.RED);
            case PHYSICS -> Ropeways.CONSTANTS.translatable("cable_car_printer.warning.physics").withStyle(ChatFormatting.RED);
            default -> Ropeways.CONSTANTS.translatable("cable_car_printer.count");
        };
    }

    public boolean aligned() {
        return status != Status.NOT_ALIGNED;
    }

    public List<AABB> preview() {
        return preview;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) return;
        boolean run = ++timer >= INTERVAL;
        if (!run && !previewDirty && line == null) return;
        if (run) timer = 0;

        RopewaySavedData data = RopewaySavedData.get(server);
        RopeCircuit master;
        double s;
        if (run || previewDirty || line == null) {
            Vec3 center = Vec3.atCenterOf(worldPosition);
            RopeCircuit hit = locate(server, data);
            master = hit == null ? null : hit.linkedTo() == null ? hit : data.circuit(hit.linkedTo());
            s = master == null ? -1 : master.path().closest(center, master == hit ? 2 : REACH * 2);
        } else {
            master = data.circuit(line);
            s = lineS;
        }
        if (master == null || s < 0) {
            line = null;
            if (reserved != null) releaseAnywhere(data);
            previewDirty = false;
            update(Status.NOT_ALIGNED, 0, 0, List.of(), List.of());
            return;
        }
        line = master.id();
        lineS = s;
        if (reserved != null && master.carrier(reserved) == null) {
            reserved = null;
            setChanged();
        }
        if (master.hasSubLevelCarriers()) {
            if (reserved != null) release(data, master);
            previewDirty = false;
            update(Status.PHYSICS, 0, master.carriers().size(), List.of(), List.of());
            return;
        }

        if (template != null && !templateClean) {
            template = RopewayContraptionEntity.fromTemplate(server, template, List.of(), new double[0]).template();
            templateClean = true;
            setChanged();
        }
        if (template == null) capture(server, data, master, s);
        if (template != null && target.getValue() == 0 && master.carriers().isEmpty()) forget();

        Status next = template == null ? Status.NO_MODEL : Status.READY;
        List<ItemStack> lacking = List.of();
        int count = master.carriers().size();
        if (!settled) {
            settled = true;
            if (count > target.getValue()) target.setValue(count);
            setChanged();
        }
        if (template == null) {
            if (reserved != null) release(data, master);
        } else if (reserved != null && count > target.getValue()) {
            release(data, master);
        } else if (reserved != null) {
            next = Status.MAKING_ROOM;
            lacking = missing;
            List<RopeCircuit> circuits = circuits(data, master);
            if (circuits == null) {
                release(data, master);
                next = Status.NO_SECOND_CABLE;
            } else {
                lacking = settle(server, circuits, s, lacking);
                if (!lacking.isEmpty()) next = Status.MISSING;
                else if (reserved == null) next = Status.READY;
            }
        } else if (count > target.getValue()) {
            dismantle(server, master, s);
        } else if (!run) {
            if (status == Status.MISSING || status == Status.NO_SECOND_CABLE) next = status;
            lacking = missing;
        } else if (count < target.getValue()) {
            List<RopeCircuit> circuits = circuits(data, master);
            if (circuits == null) next = Status.NO_SECOND_CABLE;
            else lacking = launch(server, data, circuits, s);
            if (!lacking.isEmpty()) next = Status.MISSING;
            else if (reserved != null) next = Status.MAKING_ROOM;
        }

        int fits = template == null ? 0 : master.capacity(halfLength);
        List<AABB> boxes = previewDirty || run ? buildPreview(master, s, fits) : preview;
        previewDirty = false;
        update(next, fits, master.carriers().size(), lacking, boxes);
    }

    private void update(Status status, int capacity, int onLine, List<ItemStack> missing, List<AABB> preview) {
        boolean changed = status != this.status || capacity != this.capacity || onLine != this.onLine
                || !sameStacks(missing, this.missing) || !preview.equals(this.preview);
        this.status = status;
        this.capacity = capacity;
        this.onLine = onLine;
        this.missing = missing;
        this.preview = preview;
        BlockState state = getBlockState();
        if (level != null && state.hasProperty(CableCarPrinterBlock.ACTIVE) && state.getValue(CableCarPrinterBlock.ACTIVE) != aligned())
            level.setBlock(worldPosition, state.setValue(CableCarPrinterBlock.ACTIVE, aligned()), Block.UPDATE_ALL);
        if (changed) {
            setChanged();
            sendData();
        }
    }

    private static boolean sameStacks(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (!ItemStack.matches(a.get(i), b.get(i))) return false;
        return true;
    }

    @Nullable
    private RopeCircuit locate(ServerLevel server, RopewaySavedData data) {
        Direction.Axis axis = getBlockState().getValue(CableCarPrinterBlock.AXIS);
        if (attachedTo != null) {
            RopeLinkBehaviour link = RopeLinkBehaviour.get(server, attachedTo);
            RopeCircuit circuit = data.circuitAt(worldPosition);
            if (link != null && link.printers().get(worldPosition) == axis && circuit != null) return circuit;
            detach(server, data);
        }
        BlockPos wheel = PrinterPlacement.station(server, data, worldPosition, axis);
        if (wheel != null) return data.circuitAt(wheel);
        RopeLinkBehaviour link = PrinterPlacement.span(server, data, worldPosition, axis);
        if (link == null) return null;
        link.attachPrinter(worldPosition, axis);
        if (!data.refreshNode(server, link.getPos()) || data.circuitAt(worldPosition) == null) {
            link.detachPrinter(worldPosition);
            data.refreshNode(server, link.getPos());
            return null;
        }
        attachedTo = link.getPos();
        setChanged();
        return data.circuitAt(worldPosition);
    }

    private void detach(ServerLevel server, RopewaySavedData data) {
        BlockPos owner = attachedTo;
        attachedTo = null;
        setChanged();
        if (owner == null) return;
        RopeLinkBehaviour link = RopeLinkBehaviour.get(server, owner);
        if (link == null) return;
        link.detachPrinter(worldPosition);
        data.refreshNode(server, owner);
    }

    private void capture(ServerLevel server, RopewaySavedData data, RopeCircuit master, double s) {
        for (UUID id : master.carriers().keySet()) {
            RopeCircuit.Carrier passing = master.carrier(id);
            if (passing == null || !master.passing(passing, s, WINDOW)) continue;
            if (!(server.getEntity(id) instanceof RopewayContraptionEntity entity) || entity.getContraption() == null) continue;
            List<Attachment> attachments = entity.getRopeAttachments();
            if (attachments.isEmpty() || !attachments.getFirst().circuit().equals(master.id())) continue;
            double[] u = new double[attachments.size()];
            boolean valid = true;
            for (int i = 0; i < u.length; i++) {
                RopeCircuit circuit = data.circuit(attachments.get(i).circuit());
                RopeCircuit.Carrier carrier = circuit == null ? null : circuit.carrier(id);
                if (carrier == null) {
                    valid = false;
                    break;
                }
                u[i] = circuit.uOf(carrier);
            }
            if (!valid) continue;
            offsets = new double[u.length];
            for (int i = 0; i < u.length; i++) offsets[i] = frac(u[i] - u[0]);
            halfLength = Objects.requireNonNull(master.carrier(id)).halfLength();
            localBounds = entity.getContraption().bounds;
            localClamp = attachments.getFirst().clamp();
            initialHeading = entity.getInitialHeading();
            template = entity.template();
            templateClean = true;
            AABB saved = copyBox(master, master.sOf(passing));
            burst(server, saved, SAVED_PARTICLE);
            Vec3 at = saved.getCenter();
            server.playSound(null, at.x, at.y, at.z, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1, 1);
            cost = null;
            previewDirty = true;
            setChanged();
            return;
        }
    }

    private void forget() {
        template = null;
        cost = null;
        offsets = new double[0];
        previewDirty = true;
        setChanged();
    }

    @Nullable
    private List<RopeCircuit> circuits(RopewaySavedData data, RopeCircuit master) {
        List<RopeCircuit> circuits = new ArrayList<>();
        circuits.add(master);
        if (offsets.length < 2) return circuits;
        for (RopeCircuit other : data.circuits()) {
            if (master.id().equals(other.linkedTo())) {
                circuits.add(other);
                return circuits;
            }
        }
        return null;
    }

    private List<StackRequirement> cost(ServerLevel server) {
        if (cost == null) {
            Contraption contraption = template == null ? null
                    : RopewayContraptionEntity.fromTemplate(server, template, List.of(), new double[0]).getContraption();
            cost = contraption == null ? List.of() : CarrierCost.of(contraption);
        }
        return cost;
    }

    private List<ItemStack> launch(ServerLevel server, RopewaySavedData data, List<RopeCircuit> circuits, double s) {
        RopeCircuit master = circuits.getFirst();
        double u0 = master.uAt(s);
        double[] u = new double[circuits.size()];
        for (int i = 0; i < u.length; i++) u[i] = frac(u0 + offsets[i]);

        List<IItemHandler> inventories = CarrierCost.inventories(server, worldPosition);
        List<StackRequirement> needed = cost(server);
        List<ItemStack> lacking = CarrierCost.missing(inventories, needed);
        if (!lacking.isEmpty()) return lacking;

        for (int i = 0; i < u.length; i++) {
            if (circuits.get(i).checkPlacement(u[i], halfLength) == null) continue;
            for (RopeCircuit circuit : circuits) if (!circuit.hasRoomFor(halfLength)) return List.of();
            reserved = UUID.randomUUID();
            double gap = master.nextGapCenter(u0);
            for (int k = 0; k < u.length; k++) {
                circuits.get(k).addCarrier(reserved, frac(gap + offsets[k]), halfLength);
                circuits.get(k).markReserved(reserved);
            }
            data.spreadEvenly(master);
            setChanged();
            return List.of();
        }
        if (!CarrierCost.take(inventories, needed)) return CarrierCost.missing(inventories, needed);
        spawn(server, circuits, u);
        data.spreadEvenly(master);
        return List.of();
    }

    private List<ItemStack> settle(ServerLevel server, List<RopeCircuit> circuits, double s, List<ItemStack> lacking) {
        RopeCircuit master = circuits.getFirst();
        RopeCircuit.Carrier slot = master.carrier(reserved);
        if (slot == null || !master.passing(slot, s, WINDOW)) return lacking;

        List<IItemHandler> inventories = CarrierCost.inventories(server, worldPosition);
        List<StackRequirement> needed = cost(server);
        List<ItemStack> shortfall = CarrierCost.missing(inventories, needed);
        if (!shortfall.isEmpty()) return shortfall;

        double[] u = new double[circuits.size()];
        for (int i = 0; i < u.length; i++) {
            RopeCircuit.Carrier c = circuits.get(i).carrier(reserved);
            if (c == null) return List.of();
            u[i] = circuits.get(i).uOf(c);
        }
        if (!CarrierCost.take(inventories, needed)) return CarrierCost.missing(inventories, needed);
        List<UUID> ids = new ArrayList<>();
        for (RopeCircuit circuit : circuits) ids.add(circuit.id());
        RopewayContraptionEntity copy = RopewayContraptionEntity.fromTemplate(server, Objects.requireNonNull(template), ids, u);
        for (RopeCircuit circuit : circuits) circuit.replaceCarrier(reserved, copy.getUUID());
        reserved = null;
        setChanged();
        printed(server, copyBox(master, master.sOf(u[0])));
        RopewayContraptionEntity.place(server, copy);
        return List.of();
    }

    private void spawn(ServerLevel server, List<RopeCircuit> circuits, double[] u) {
        List<UUID> ids = new ArrayList<>();
        for (RopeCircuit circuit : circuits) ids.add(circuit.id());
        RopewayContraptionEntity copy = RopewayContraptionEntity.fromTemplate(server, Objects.requireNonNull(template), ids, u);
        for (int i = 0; i < u.length; i++) circuits.get(i).addCarrier(copy.getUUID(), u[i], halfLength);
        printed(server, copyBox(circuits.getFirst(), circuits.getFirst().sOf(u[0])));
        RopewayContraptionEntity.place(server, copy);
    }

    private AABB copyBox(RopeCircuit master, double s) {
        RopePath path = master.path();
        Vec3 heading = path.heading(s);
        float yaw = heading == null ? 0 : (float) (RopewayContraptionEntity.headingDegrees(heading) - initialHeading);
        return rotated(path.point(s), yaw);
    }

    private static void printed(ServerLevel server, AABB box) {
        burst(server, box, ParticleTypes.END_ROD);
        AllSoundEvents.WORLDSHAPER_PLACE.playAt(server, box.getCenter(), 1, 1, false);
    }

    private static void burst(ServerLevel server, AABB box, ParticleOptions particle) {
        RandomSource random = server.getRandom();
        int count = Mth.clamp((int) (box.getXsize() * box.getYsize() * box.getZsize() * 6), 40, 160);
        for (int i = 0; i < count; i++)
            server.sendParticles(particle,
                    box.minX + random.nextDouble() * box.getXsize(),
                    box.minY + random.nextDouble() * box.getYsize(),
                    box.minZ + random.nextDouble() * box.getZsize(),
                    1, 0, 0, 0, 0.03);
    }

    private void release(RopewaySavedData data, RopeCircuit master) {
        UUID id = reserved;
        reserved = null;
        setChanged();
        if (id == null) return;
        master.removeCarrier(id);
        for (RopeCircuit other : data.circuits())
            if (master.id().equals(other.linkedTo())) other.removeCarrier(id);
        data.spreadEvenly(master);
    }

    @Override
    public void destroy() {
        super.destroy();
        if (!(level instanceof ServerLevel server)) return;
        RopewaySavedData data = RopewaySavedData.get(server);
        detach(server, data);
        releaseAnywhere(data);
    }

    private void releaseAnywhere(RopewaySavedData data) {
        if (reserved == null) return;
        for (RopeCircuit circuit : data.circuits()) {
            if (circuit.carrier(reserved) == null) continue;
            RopeCircuit master = circuit.linkedTo() == null ? circuit : data.circuit(circuit.linkedTo());
            release(data, master == null ? circuit : master);
            return;
        }
        reserved = null;
    }

    private void dismantle(ServerLevel server, RopeCircuit master, double s) {
        for (UUID id : List.copyOf(master.carriers().keySet())) {
            if (master.parked().containsKey(id)) continue;
            RopeCircuit.Carrier carrier = Objects.requireNonNull(master.carrier(id));
            if (!master.passing(carrier, s, WINDOW)) continue;
            if (!(server.getEntity(id) instanceof RopewayContraptionEntity entity) || entity.isVehicle() || entity.getContraption() == null) continue;
            List<ItemStack> items = CarrierCost.refund(entity.getContraption());
            burst(server, entity.getBoundingBox(), ParticleTypes.CLOUD);
            entity.discard();
            CarrierCost.give(server, worldPosition, CarrierCost.inventories(server, worldPosition), items);
            return;
        }
    }

    private List<AABB> buildPreview(RopeCircuit master, double s, int fits) {
        int count = Math.min(Math.min(target.getValue(), Math.max(fits, 0)), MAX_PREVIEW);
        if (template == null || count <= 0) return List.of();
        RopePath path = master.path();
        List<AABB> boxes = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            double sk = s + k * path.cycle() / count;
            Vec3 point = path.point(sk);
            Vec3 heading = path.heading(sk);
            float yaw = heading == null ? 0 : (float) (RopewayContraptionEntity.headingDegrees(heading) - initialHeading);
            boxes.add(rotated(point, yaw));
        }
        return boxes;
    }

    private AABB rotated(Vec3 point, float yaw) {
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            Vec3 corner = new Vec3((i & 1) == 0 ? localBounds.minX : localBounds.maxX,
                    (i & 2) == 0 ? localBounds.minY : localBounds.maxY,
                    (i & 4) == 0 ? localBounds.minZ : localBounds.maxZ);
            Vec3 world = point.add(VecHelper.rotate(corner.subtract(localClamp), yaw, Direction.Axis.Y));
            minX = Math.min(minX, world.x);
            minY = Math.min(minY, world.y);
            minZ = Math.min(minZ, world.z);
            maxX = Math.max(maxX, world.x);
            maxY = Math.max(maxY, world.y);
            maxZ = Math.max(maxZ, world.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Ropeways.CONSTANTS.translatable("cable_car_printer.title")));
        line(tooltip, Ropeways.CONSTANTS.translatable("cable_car_printer.printed", onLine, target.getValue()), ChatFormatting.DARK_GRAY);
        if (status == Status.PHYSICS) line(tooltip, Ropeways.CONSTANTS.translatable("cable_car_printer.warning.physics"), ChatFormatting.RED);
        if (status == Status.MISSING) {
            line(tooltip, Ropeways.CONSTANTS.translatable("cable_car_printer.missing"), ChatFormatting.GOLD);
            for (int i = 0; i < missing.size() && i < MISSING_LINES; i++) {
                ItemStack stack = missing.get(i);
                tooltip.add(Component.literal("     " + stack.getCount() + "x ").append(stack.getHoverName()).withStyle(ChatFormatting.GRAY));
            }
            if (missing.size() > MISSING_LINES)
                tooltip.add(Component.literal("     ...").withStyle(ChatFormatting.DARK_GRAY));
        }
        return true;
    }

    private static void line(List<Component> tooltip, Component text, ChatFormatting color) {
        tooltip.add(Component.literal("    ").append(text).withStyle(color));
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Status", status.ordinal());
        tag.putInt("Capacity", capacity);
        tag.putInt("OnLine", onLine);
        tag.putBoolean("Settled", settled);
        ListTag lacking = new ListTag();
        for (ItemStack stack : missing) lacking.add(stack.saveOptional(registries));
        tag.put("Missing", lacking);
        if (clientPacket) {
            ListTag boxes = new ListTag();
            for (AABB box : preview) {
                CompoundTag b = new CompoundTag();
                b.putDouble("X0", box.minX);
                b.putDouble("Y0", box.minY);
                b.putDouble("Z0", box.minZ);
                b.putDouble("X1", box.maxX);
                b.putDouble("Y1", box.maxY);
                b.putDouble("Z1", box.maxZ);
                boxes.add(b);
            }
            tag.put("Preview", boxes);
            return;
        }
        if (attachedTo != null) tag.put("AttachedTo", NbtUtils.writeBlockPos(attachedTo));
        if (reserved != null) tag.putUUID("Reserved", reserved);
        if (template == null) return;
        CompoundTag model = new CompoundTag();
        model.put("Entity", template);
        model.putDouble("Half", halfLength);
        model.putFloat("InitialHeading", initialHeading);
        ListTag list = new ListTag();
        for (double offset : offsets) {
            CompoundTag o = new CompoundTag();
            o.putDouble("U", offset);
            list.add(o);
        }
        model.put("Offsets", list);
        model.putDouble("CX", localClamp.x);
        model.putDouble("CY", localClamp.y);
        model.putDouble("CZ", localClamp.z);
        model.putDouble("X0", localBounds.minX);
        model.putDouble("Y0", localBounds.minY);
        model.putDouble("Z0", localBounds.minZ);
        model.putDouble("X1", localBounds.maxX);
        model.putDouble("Y1", localBounds.maxY);
        model.putDouble("Z1", localBounds.maxZ);
        tag.put("Model", model);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        Status[] statuses = Status.values();
        status = statuses[Mth.clamp(tag.getInt("Status"), 0, statuses.length - 1)];
        if (clientPacket) target.setLabel(valueLabel());
        capacity = tag.getInt("Capacity");
        onLine = tag.getInt("OnLine");
        settled = tag.getBoolean("Settled");
        List<ItemStack> lacking = new ArrayList<>();
        for (Tag t : tag.getList("Missing", Tag.TAG_COMPOUND)) {
            ItemStack stack = ItemStack.parseOptional(registries, (CompoundTag) t);
            if (!stack.isEmpty()) lacking.add(stack);
        }
        missing = lacking;
        if (clientPacket) {
            List<AABB> boxes = new ArrayList<>();
            for (Tag t : tag.getList("Preview", Tag.TAG_COMPOUND)) {
                CompoundTag b = (CompoundTag) t;
                boxes.add(new AABB(b.getDouble("X0"), b.getDouble("Y0"), b.getDouble("Z0"), b.getDouble("X1"), b.getDouble("Y1"), b.getDouble("Z1")));
            }
            preview = boxes;
            return;
        }
        attachedTo = NbtUtils.readBlockPos(tag, "AttachedTo").orElse(null);
        reserved = tag.hasUUID("Reserved") ? tag.getUUID("Reserved") : null;
        if (!tag.contains("Model")) {
            template = null;
            return;
        }
        CompoundTag model = tag.getCompound("Model");
        template = model.getCompound("Entity");
        templateClean = false;
        halfLength = model.getDouble("Half");
        initialHeading = model.getFloat("InitialHeading");
        ListTag list = model.getList("Offsets", Tag.TAG_COMPOUND);
        offsets = new double[list.size()];
        for (int i = 0; i < offsets.length; i++) offsets[i] = list.getCompound(i).getDouble("U");
        localClamp = new Vec3(model.getDouble("CX"), model.getDouble("CY"), model.getDouble("CZ"));
        localBounds = new AABB(model.getDouble("X0"), model.getDouble("Y0"), model.getDouble("Z0"),
                model.getDouble("X1"), model.getDouble("Y1"), model.getDouble("Z1"));
        cost = null;
        previewDirty = true;
    }
}
