package net.liukrast.ropeways.client.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.CableCarPrinterBlock;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.liukrast.ropeways.world.level.ropeway.RopeGeometry;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopePath;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class CableCarPrinterScenes {
    private static final double ASSEMBLY_LIFT = 2 / 16d;
    private static final float RPM = 64;
    private static final int COPIES = 2;

    private static final AABB CABIN = new AABB(5, 2, 6, 6, 5, 7);

    private CableCarPrinterScenes() {}

    private static int say(CreateSceneBuilder scene, String text, Vec3 target) {
        int duration = say(scene, text, target, 0);
        scene.idle(duration + 10);
        return duration;
    }

    private static int say(CreateSceneBuilder scene, String text, Vec3 target, int delay) {
        int duration = Math.max(60, 30 + text.length());
        scene.overlay().showText(duration).text(text).placeNearTarget().pointAt(target);
        if (delay > 0) scene.idle(delay);
        return duration - delay;
    }

    public static void printing(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cable_car_printer", "Filling a line with the Cable Car Printer");
        scene.configureBasePlate(1, 0, 15);
        scene.scaleSceneView(0.5f);
        scene.setSceneOffsetY(-4);
        scene.addInstruction(ponder -> {
            var rotation = ponder.getTransform().yRotation;
            rotation.startWithValue(rotation.getChaseTarget() + 90);
        });

        BlockPos driver = util.grid().at(3, 4, 2);
        BlockPos station = util.grid().at(13, 4, 12);
        BlockPos printerPos = util.grid().at(5, 4, 2);
        BlockPos barrelPos = util.grid().at(6, 4, 2);
        BlockPos gripPos = util.grid().at(5, 4, 6);
        Selection printer = util.select().position(printerPos);
        Selection barrel = util.select().position(barrelPos);
        Selection grip = util.select().position(gripPos);
        Selection tanks = util.select().fromTo(5, 2, 6, 5, 3, 6);
        Selection kinetics = util.select().fromTo(0, 0, 2, 3, 3, 2)
                .add(util.select().position(driver))
                .add(util.select().position(station));
        Vec3 clamp = CableGripBlockEntity.clampPoint(gripPos);
        Vec3 printerTop = util.vector().topOf(printerPos);

        scene.world().modifyBlock(printerPos, state -> state.setValue(CableCarPrinterBlock.ACTIVE, false), false);
        scene.world().showSection(util.select().fromTo(1, 0, 0, 15, 0, 14), Direction.UP);
        scene.idle(10);
        scene.addInstruction(ponder -> RopeChains.invalidate());
        scene.world().showSection(util.select().layersFrom(1).add(util.select().position(0, 0, 2))
                .substract(printer).substract(barrel).substract(grip).substract(tanks), Direction.DOWN);
        scene.idle(30);

        scene.world().setKineticSpeed(kinetics, RPM);
        scene.idle(30);

        scene.addKeyframe();
        scene.world().showSection(printer, Direction.DOWN);
        scene.idle(20);
        say(scene, "The Cable Car Printer fills a whole line with contraptions", printerTop);
        scene.world().modifyBlock(printerPos, state -> state.setValue(CableCarPrinterBlock.ACTIVE, true), false);
        scene.idle(5);
        say(scene, "Its lights turn on once it is placed correctly", printerTop);

        ElementLink<WorldSectionElement> gripSection = scene.world().showIndependentSection(grip, Direction.DOWN);
        ElementLink<WorldSectionElement> load = scene.world().showIndependentSection(tanks, Direction.DOWN);
        List<Cabin> copies = new ArrayList<>();
        for (int i = 0; i < COPIES; i++)
            copies.add(new Cabin(scene.world().showIndependentSection(grip, Direction.DOWN), scene.world().showIndependentSection(tanks, Direction.DOWN)));
        scene.world().configureCenterOfRotation(gripSection, clamp);
        scene.world().configureCenterOfRotation(load, clamp);
        for (Cabin copy : copies) {
            scene.world().configureCenterOfRotation(copy.grip(), clamp);
            scene.world().configureCenterOfRotation(copy.load(), clamp);
        }
        scene.addInstruction(ponder -> copies.forEach(copy -> copy.show(ponder, 0, false)));
        scene.idle(20);

        scene.overlay().showControls(Vec3.atCenterOf(gripPos).add(0, 0.5, 0), Pointing.DOWN, 40).rightClick().whileSneaking();
        int assemble = say(scene, "Assemble one contraption on the line", clamp, 10);
        scene.world().rotateSection(gripSection, 0, 180, 0, 10);
        scene.world().moveSection(gripSection, new Vec3(0, ASSEMBLY_LIFT, 0), 10);
        scene.world().moveSection(load, new Vec3(0, ASSEMBLY_LIFT, 0), 10);
        scene.idle(assemble + 10);

        Line line = new Line(new Cabin(gripSection, load), copies, driver, clamp, Vec3.atCenterOf(printerPos), CABIN);
        scene.addInstruction(line);
        int model = say(scene, "When it passes through the printer, it becomes the model for the copies", printerTop, 0);
        scene.overlay().showOutline(PonderPalette.GREEN, "model", printer, model);
        scene.idle(model + 10);

        scene.addKeyframe();
        scene.overlay().showControls(printerTop, Pointing.DOWN, 60).rightClick();
        say(scene, "The value box sets how many contraptions the line should have", printerTop);

        scene.world().showSection(barrel, Direction.DOWN);
        scene.idle(10);
        int materials = say(scene, "Each copy is built with the materials found in adjacent inventories", util.vector().topOf(barrelPos), 0);
        scene.overlay().showOutline(PonderPalette.GREEN, "materials", barrel, materials);
        scene.idle(materials + 10);

        scene.addKeyframe();
        scene.addInstruction(ponder -> line.target = COPIES + 1);
        say(scene, "New contraptions leave the printer as soon as there is room for them on the cable", printerTop);
        scene.idle(80);

        scene.addKeyframe();
        scene.overlay().showControls(printerTop, Pointing.DOWN, 60).rightClick();
        scene.addInstruction(ponder -> line.target = 1);
        say(scene, "Lowering the number takes extra contraptions apart as they pass, returning their materials", printerTop);
        scene.idle(120);
        scene.markAsFinished();
    }

    private record Cabin(ElementLink<WorldSectionElement> grip, ElementLink<WorldSectionElement> load) {
        void show(PonderScene scene, float fade, boolean visible) {
            scene.resolveOptional(grip).ifPresent(e -> apply(e, fade, visible));
            scene.resolveOptional(load).ifPresent(e -> apply(e, fade, visible));
        }

        private static void apply(WorldSectionElement element, float fade, boolean visible) {
            element.setVisible(visible);
            element.setFadeVec(Vec3.ZERO);
            element.setFade(fade);
        }

        void place(PonderScene scene, Vec3 offset, double yaw) {
            scene.resolveOptional(grip).ifPresent(e -> move(e, offset, yaw + 180));
            scene.resolveOptional(load).ifPresent(e -> move(e, offset, yaw));
        }

        private static void move(WorldSectionElement element, Vec3 offset, double yaw) {
            element.setAnimatedOffset(offset, false);
            element.setAnimatedRotation(new Vec3(0, yaw, 0), false);
        }
    }

    private static final class Rider {
        final Cabin cabin;
        double s;
        double yaw;
        int fade;
        boolean active;
        boolean leaving;

        Rider(Cabin cabin) {
            this.cabin = cabin;
        }
    }

    private static final class Line extends TickingInstruction {
        private static final int FADE = 10;
        private final Rider original;
        private final List<Rider> copies = new ArrayList<>();
        private final BlockPos driver;
        private final Vec3 clamp;
        private final Vec3 printer;
        private final AABB cabin;
        private final List<BlockPos> sheaves = new ArrayList<>();
        int target = 1;
        private RopePath path;
        private double start;
        private double printerS;
        private double speed;
        private double initialHeading;

        Line(Cabin original, List<Cabin> copies, BlockPos driver, Vec3 clamp, Vec3 printer, AABB cabin) {
            super(false, Integer.MAX_VALUE);
            this.original = new Rider(original);
            for (Cabin copy : copies) this.copies.add(new Rider(copy));
            this.driver = driver;
            this.clamp = clamp;
            this.printer = printer;
            this.cabin = cabin;
        }

        @Override
        protected void firstTick(PonderScene scene) {
            super.firstTick(scene);
            target = 1;
            RopeChains.invalidate();
            List<RopeNode> nodes = RopewaySavedData.collectLoop(scene.getWorld(), driver);
            path = nodes == null ? null : RopePath.build(nodes);
            sheaves.clear();
            if (nodes != null)
                for (RopeNode node : nodes)
                    if (!sheaves.contains(node.pos()) && scene.getWorld().getBlockEntity(node.pos()) instanceof SheaveBlockEntity)
                        sheaves.add(node.pos());
            if (path == null || !path.isValid()) return;
            start = original.s = Math.max(path.closest(clamp, 2), 0);
            printerS = Math.max(path.closest(printer, 2), 0);
            speed = ropeSpeed(nodes);
            Vec3 heading = path.heading(start);
            initialHeading = heading == null ? 0 : RopewayContraptionEntity.headingDegrees(heading);
            original.yaw = 0;
            original.active = true;
            for (Rider copy : copies) {
                copy.active = false;
                copy.leaving = false;
                copy.fade = 0;
            }
        }

        @Override
        public void tick(PonderScene scene) {
            super.tick(scene);
            if (path == null || !path.isValid()) return;
            move(scene, original);
            for (Rider copy : copies) {
                if (!copy.active) continue;
                double before = copy.s;
                move(scene, copy);
                if (copy.leaving) {
                    copy.fade--;
                    copy.cabin.show(scene, Math.max(copy.fade, 0) / (float) FADE, copy.fade > 0);
                    if (copy.fade <= 0) copy.active = false;
                } else {
                    if (copy.fade < FADE) copy.cabin.show(scene, ++copy.fade / (float) FADE, true);
                    if (active() > target && crosses(before, copy.s)) {
                        copy.leaving = true;
                        burst(scene, copy, ParticleTypes.CLOUD);
                    }
                }
            }
            if (active() < target && roomAtPrinter()) spawn(scene);
            for (BlockPos pos : sheaves) {
                if (!(scene.getWorld().getBlockEntity(pos) instanceof SheaveBlockEntity sheave)) continue;
                sheave.clampPassing(clamp.add(path.point(original.s).subtract(path.point(start))));
                for (Rider copy : copies)
                    if (copy.active) sheave.clampPassing(clamp.add(path.point(copy.s).subtract(path.point(start))));
            }
        }

        private int active() {
            int count = 1;
            for (Rider copy : copies) if (copy.active && !copy.leaving) count++;
            return count;
        }

        private boolean crosses(double before, double after) {
            double cycle = path.cycle();
            double a = path.wrapS(before - printerS), b = path.wrapS(after - printerS);
            return speed >= 0 ? b < a && a > cycle / 2 : b > a && a < cycle / 2;
        }

        private boolean roomAtPrinter() {
            double cycle = path.cycle();
            double spacing = cycle / target * 0.98;
            if (distance(original.s) < spacing) return false;
            for (Rider copy : copies)
                if (copy.active && distance(copy.s) < spacing) return false;
            return true;
        }

        private double distance(double s) {
            double d = path.wrapS(s - printerS);
            return Math.min(d, path.cycle() - d);
        }

        private void spawn(PonderScene scene) {
            for (Rider copy : copies) {
                if (copy.active) continue;
                copy.active = true;
                copy.leaving = false;
                copy.fade = 0;
                copy.s = printerS;
                Vec3 heading = path.heading(printerS);
                copy.yaw = heading == null ? 0 : Mth.wrapDegrees(RopewayContraptionEntity.headingDegrees(heading) - initialHeading);
                place(scene, copy);
                copy.cabin.show(scene, 0, true);
                burst(scene, copy, ParticleTypes.END_ROD);
                return;
            }
        }

        private void burst(PonderScene scene, Rider rider, ParticleOptions particle) {
            AABB box = cabin.move(path.point(rider.s).subtract(path.point(start)));
            RandomSource random = scene.getWorld().getRandom();
            for (int i = 0; i < 60; i++)
                scene.getWorld().addParticle(particle,
                        box.minX + random.nextDouble() * box.getXsize(),
                        box.minY + random.nextDouble() * box.getYsize(),
                        box.minZ + random.nextDouble() * box.getZsize(),
                        (random.nextDouble() - .5) * .06, (random.nextDouble() - .5) * .06, (random.nextDouble() - .5) * .06);
        }

        private void move(PonderScene scene, Rider rider) {
            rider.s += speed;
            Vec3 heading = path.heading(rider.s);
            if (heading != null) rider.yaw += Mth.wrapDegrees(RopewayContraptionEntity.headingDegrees(heading) - initialHeading - rider.yaw);
            place(scene, rider);
        }

        private void place(PonderScene scene, Rider rider) {
            Vec3 offset = path.point(rider.s).subtract(path.point(start)).add(0, ASSEMBLY_LIFT, 0);
            rider.cabin.place(scene, offset, rider.yaw);
        }

        private double ropeSpeed(List<RopeNode> nodes) {
            for (int i = 0; i < nodes.size(); i++) {
                RopeNode node = nodes.get(i);
                if (!node.pos().equals(driver)) continue;
                RopeGeometry.Wrap wrap = path.wraps().get(i);
                double winding = node.axis().dot(wrap.radial().cross(wrap.side()));
                double surface = RPM / 1200d * Math.PI * 2 * node.radius();
                return winding < 0 ? -surface : surface;
            }
            return 0;
        }
    }
}
