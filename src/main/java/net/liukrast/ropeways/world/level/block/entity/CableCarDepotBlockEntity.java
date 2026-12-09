package net.liukrast.ropeways.world.level.block.entity;

import com.google.common.collect.ImmutableList;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class CableCarDepotBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final double REACH = 16;
    private static final int INTERVAL = 20;
    private static final double DISMANTLE_WINDOW = 2;
    private static final int UNKNOWN_CAPACITY = 64;
    private static final int LIMIT = 512;
    private static final int MAX_PREVIEW = 256;
    private static final int MISSING_LINES = 6;

    public enum Status { NO_CABLE, NO_MODEL, NO_SECOND_CABLE, MISSING, READY }

    public ScrollValueBehaviour target;
    @Nullable private CompoundTag template;
    private double[] offsets = new double[0];
    private double halfLength;
    private AABB localBounds = new AABB(BlockPos.ZERO);
    private Vec3 localClamp = Vec3.ZERO;
    private float initialHeading;
    @Nullable private List<StackRequirement> cost;
    private int capacity;
    private int onLine;
    private Status status = Status.NO_CABLE;
    private List<ItemStack> missing = List.of();
    private List<AABB> preview = List.of();
    private boolean previewDirty = true;
    private int timer;

    public CableCarDepotBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.CABLE_CAR_DEPOT.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        target = new ScrollValueBehaviour(Ropeways.CONSTANTS.translatable("cable_car_depot.count"), this,
                new CenteredSideValueBoxTransform((state, direction) -> direction.getAxis().isHorizontal())) {
            @Override
            public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
                return new ValueSettingsBoard(label, boardMax(), 10, ImmutableList.of(Ropeways.CONSTANTS.translatable("cable_car_depot.cable_cars")),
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
        target.withCallback(v -> previewDirty = true);
        behaviours.add(target);
    }

    private int boardMax() {
        return capacity > 0 ? Math.min(capacity, LIMIT) : UNKNOWN_CAPACITY;
    }

    public List<AABB> preview() {
        return preview;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) return;
        boolean run = ++timer >= INTERVAL;
        if (!run && !previewDirty) return;
        if (run) timer = 0;

        RopewaySavedData data = RopewaySavedData.get(server);
        Vec3 center = Vec3.atCenterOf(worldPosition);
        RopewaySavedData.RopeHit hit = data.findRope(center, REACH, List.of());
        RopeCircuit master = hit == null ? null : hit.circuit().linkedTo() == null ? hit.circuit() : data.circuit(hit.circuit().linkedTo());
        double s = master == null ? -1 : master == hit.circuit() ? hit.s() : master.path().closest(center, REACH * 2);
        if (master == null || s < 0) {
            update(Status.NO_CABLE, 0, 0, List.of(), List.of());
            return;
        }

        if (template == null) capture(server, data, master);
        if (template != null && target.getValue() == 0 && master.carriers().isEmpty()) forget();

        Status next = template == null ? Status.NO_MODEL : Status.READY;
        List<ItemStack> lacking = List.of();
        if (template != null && !run) {
            if (status == Status.MISSING || status == Status.NO_SECOND_CABLE) next = status;
            lacking = missing;
        } else if (template != null) {
            int count = master.carriers().size();
            if (count < target.getValue()) {
                List<RopeCircuit> circuits = circuits(data, master);
                if (circuits == null) next = Status.NO_SECOND_CABLE;
                else lacking = launch(server, data, circuits, s);
                if (!lacking.isEmpty()) next = Status.MISSING;
            } else if (count > target.getValue()) {
                dismantle(server, master, s);
            }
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

    private void capture(ServerLevel server, RopewaySavedData data, RopeCircuit master) {
        for (UUID id : master.carriers().keySet()) {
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

        for (int i = 0; i < u.length; i++)
            if (circuits.get(i).checkPlacement(u[i], halfLength) != null) return List.of();
        if (!CarrierCost.take(inventories, needed)) return CarrierCost.missing(inventories, needed);

        List<UUID> ids = new ArrayList<>();
        for (RopeCircuit circuit : circuits) ids.add(circuit.id());
        RopewayContraptionEntity copy = RopewayContraptionEntity.fromTemplate(server, Objects.requireNonNull(template), ids, u);
        for (int i = 0; i < u.length; i++) circuits.get(i).addCarrier(copy.getUUID(), u[i], halfLength);
        RopewayContraptionEntity.place(server, copy);
        data.spreadEvenly(master);
        return List.of();
    }

    private void dismantle(ServerLevel server, RopeCircuit master, double s) {
        double cycle = master.path().cycle();
        for (UUID id : List.copyOf(master.carriers().keySet())) {
            if (master.parked().containsKey(id)) continue;
            RopeCircuit.Carrier carrier = Objects.requireNonNull(master.carrier(id));
            double d = Math.abs(master.sOf(carrier) - s);
            if (Math.min(d, cycle - d) > DISMANTLE_WINDOW) continue;
            if (!(server.getEntity(id) instanceof RopewayContraptionEntity entity) || entity.isVehicle() || entity.getContraption() == null) continue;
            List<ItemStack> items = CarrierCost.refund(entity.getContraption());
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
        tooltip.add(Component.literal("    ").append(Ropeways.CONSTANTS.translatable("cable_car_depot.title")));
        switch (status) {
            case NO_CABLE -> line(tooltip, "cable_car_depot.no_cable", ChatFormatting.GOLD);
            case NO_MODEL -> line(tooltip, "cable_car_depot.no_model", ChatFormatting.GOLD);
            case NO_SECOND_CABLE -> line(tooltip, "cable_car_depot.no_second_cable", ChatFormatting.GOLD);
            default -> {}
        }
        if (status == Status.NO_CABLE) return true;
        tooltip.add(Component.literal("    ").append(Ropeways.CONSTANTS.translatable("cable_car_depot.on_line", onLine, target.getValue()))
                .withStyle(ChatFormatting.GRAY));
        if (capacity > 0)
            tooltip.add(Component.literal("    ").append(Ropeways.CONSTANTS.translatable("cable_car_depot.capacity", capacity))
                    .withStyle(ChatFormatting.DARK_GRAY));
        if (status == Status.MISSING) {
            line(tooltip, "cable_car_depot.missing", ChatFormatting.GOLD);
            for (int i = 0; i < missing.size() && i < MISSING_LINES; i++) {
                ItemStack stack = missing.get(i);
                tooltip.add(Component.literal("     " + stack.getCount() + "x ").append(stack.getHoverName()).withStyle(ChatFormatting.GRAY));
            }
            if (missing.size() > MISSING_LINES)
                tooltip.add(Component.literal("     ...").withStyle(ChatFormatting.DARK_GRAY));
        }
        return true;
    }

    private static void line(List<Component> tooltip, String key, ChatFormatting color) {
        tooltip.add(Component.literal("    ").append(Ropeways.CONSTANTS.translatable(key)).withStyle(color));
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Status", status.ordinal());
        tag.putInt("Capacity", capacity);
        tag.putInt("OnLine", onLine);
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
        capacity = tag.getInt("Capacity");
        onLine = tag.getInt("OnLine");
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
        if (!tag.contains("Model")) {
            template = null;
            return;
        }
        CompoundTag model = tag.getCompound("Model");
        template = model.getCompound("Entity");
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
