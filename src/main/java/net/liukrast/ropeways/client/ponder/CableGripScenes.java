package net.liukrast.ropeways.client.ponder;

import com.simibubi.create.AllItems;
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
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class CableGripScenes {
    private static final double ASSEMBLY_LIFT = 2 / 16d;
    private static final float RPM = 32;

    private CableGripScenes() {}

    public static void carrying(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cable_grip", "Carrying structures with Cable Grips");
        scene.configureBasePlate(1, 0, 15);
        scene.scaleSceneView(0.5f);
        scene.setSceneOffsetY(-4);
        scene.addInstruction(ponder -> {
            var rotation = ponder.getTransform().yRotation;
            rotation.startWithValue(rotation.getChaseTarget() + 90);
        });
        scene.world().showSection(util.select().fromTo(1, 0, 0, 15, 0, 14), Direction.UP);
        scene.idle(10);

        BlockPos driver = util.grid().at(3, 4, 2);
        BlockPos station = util.grid().at(13, 4, 12);
        BlockPos gripPos = util.grid().at(5, 4, 6);
        Selection grip = util.select().position(gripPos);
        Selection tanks = util.select().fromTo(5, 2, 6, 5, 3, 6);
        Selection kinetics = util.select().fromTo(0, 0, 2, 3, 3, 2)
                .add(util.select().position(driver))
                .add(util.select().position(station));
        Vec3 clamp = CableGripBlockEntity.clampPoint(gripPos);

        scene.addInstruction(ponder -> RopeChains.invalidate());
        scene.world().showSection(util.select().layersFrom(1).add(util.select().position(0, 0, 2)).substract(grip).substract(tanks), Direction.DOWN);
        scene.idle(30);

        ElementLink<WorldSectionElement> gripSection = scene.world().showIndependentSection(grip, Direction.DOWN);
        scene.idle(10);
        ElementLink<WorldSectionElement> load = scene.world().showIndependentSection(tanks, Direction.UP);
        scene.world().configureCenterOfRotation(gripSection, clamp);
        scene.world().configureCenterOfRotation(load, clamp);
        scene.idle(20);

        scene.overlay().showText(80)
                .text("Cable Grips hang structures from a cable")
                .placeNearTarget()
                .pointAt(clamp);
        scene.idle(90);

        BlockPos lowerTank = gripPos.below(2);
        scene.overlay().showOutline(PonderPalette.GREEN, "glue", tanks, 60);
        scene.overlay().showControls(Vec3.atCenterOf(lowerTank), Pointing.RIGHT, 40)
                .withItem(AllItems.SUPER_GLUE.asStack());
        scene.idle(10);
        scene.effects().superGlue(lowerTank, Direction.UP, true);
        scene.overlay().showText(80)
                .text("Use Super Glue to attach blocks to the Grip")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(Vec3.atCenterOf(lowerTank));
        scene.idle(90);

        scene.overlay().showControls(Vec3.atCenterOf(gripPos).add(0, 0.5, 0), Pointing.DOWN, 40).rightClick().whileSneaking();
        scene.overlay().showText(80)
                .text("Right-click the Grip to clamp it onto the cable")
                .placeNearTarget()
                .pointAt(clamp);
        scene.idle(10);
        scene.world().rotateSection(gripSection, 0, 180, 0, 10);
        scene.world().moveSection(gripSection, new Vec3(0, ASSEMBLY_LIFT, 0), 10);
        scene.world().moveSection(load, new Vec3(0, ASSEMBLY_LIFT, 0), 10);
        scene.idle(80);

        scene.world().setKineticSpeed(kinetics, RPM);
        Ride first = new Ride(gripSection, load, driver, clamp, null);
        scene.addInstruction(first);
        scene.overlay().showText(80)
                .text("When the cable moves, the contraption travels along with it")
                .placeNearTarget()
                .pointAt(Vec3.atCenterOf(driver).add(0, 0.5, 0));
        scene.idle(110);

        scene.overlay().showText(80)
                .text("Contraptions slow down while passing through a Bullwheel station")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(Vec3.atCenterOf(station).add(0, 0.5, 0));
        scene.idle(100);

        Vec3 stationSpeed = util.vector().of(driver.getX() + 3 / 16d, driver.getY() + 13.25 / 16d, driver.getZ() + 0.5);
        scene.overlay().showScrollInput(stationSpeed, Direction.UP, 80);
        scene.overlay().showControls(stationSpeed, Pointing.DOWN, 80).scroll();
        scene.overlay().showText(80)
                .text("The station speed can be changed on the Bullwheel")
                .placeNearTarget()
                .pointAt(stationSpeed);
        scene.idle(100);

        ElementLink<WorldSectionElement> secondGrip = scene.world().showIndependentSection(grip, Direction.DOWN);
        ElementLink<WorldSectionElement> secondLoad = scene.world().showIndependentSection(tanks, Direction.DOWN);
        scene.world().configureCenterOfRotation(secondGrip, clamp);
        scene.world().configureCenterOfRotation(secondLoad, clamp);
        scene.idle(15);
        scene.overlay().showControls(Vec3.atCenterOf(gripPos).add(0, 0.5, 0), Pointing.DOWN, 30).rightClick().whileSneaking();
        scene.idle(5);
        scene.world().rotateSection(secondGrip, 0, 180, 0, 10);
        scene.world().moveSection(secondGrip, new Vec3(0, ASSEMBLY_LIFT, 0), 10);
        scene.world().moveSection(secondLoad, new Vec3(0, ASSEMBLY_LIFT, 0), 10);
        scene.idle(10);
        scene.addInstruction(new Ride(secondGrip, secondLoad, driver, clamp, first));
        scene.overlay().showText(90)
                .text("Contraptions added to the same cable spread out evenly along it on their own")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(clamp);
        scene.idle(140);

        scene.overlay().showText(80)
                .text("Sneak and right-click the Grip again to set the structure back down")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(clamp);
        scene.idle(90);

        scene.overlay().showText(90)
                .text("With Create: Aeronautics installed, the value box on the Grip chooses between a regular contraption and a physics contraption")
                .placeNearTarget()
                .pointAt(clamp);
        scene.idle(100);
        scene.markAsFinished();
    }

    private static final class Ride extends TickingInstruction {
        private final ElementLink<WorldSectionElement> grip;
        private final ElementLink<WorldSectionElement> load;
        private final BlockPos driver;
        private final Vec3 clamp;
        private final Ride partner;
        private RopePath path;
        private double start;
        private double s;
        private double speed;
        private double shift;
        private double shiftTarget;
        private double shiftRate;
        private double initialHeading;
        private double yaw;
        private final List<BlockPos> sheaves = new ArrayList<>();

        Ride(ElementLink<WorldSectionElement> grip, ElementLink<WorldSectionElement> load, BlockPos driver, Vec3 clamp, Ride partner) {
            super(false, Integer.MAX_VALUE);
            this.grip = grip;
            this.load = load;
            this.driver = driver;
            this.clamp = clamp;
            this.partner = partner;
        }

        private void glide(double amount, double rate) {
            shiftTarget += amount;
            shiftRate = rate;
        }

        private double position() {
            return s + shift;
        }

        @Override
        protected void firstTick(PonderScene scene) {
            super.firstTick(scene);
            RopeChains.invalidate();
            List<RopeNode> nodes = RopewaySavedData.collectLoop(scene.getWorld(), driver);
            path = nodes == null ? null : RopePath.build(nodes);
            sheaves.clear();
            if (nodes != null)
                for (RopeNode node : nodes)
                    if (!sheaves.contains(node.pos()) && scene.getWorld().getBlockEntity(node.pos()) instanceof SheaveBlockEntity)
                        sheaves.add(node.pos());
            if (path == null || !path.isValid()) return;
            start = s = Math.max(path.closest(clamp, 2), 0);
            speed = ropeSpeed(nodes);
            Vec3 heading = path.heading(s);
            initialHeading = heading == null ? 0 : RopewayContraptionEntity.headingDegrees(heading);
            yaw = 0;
            shift = shiftTarget = 0;
            if (partner == null || partner.path == null || speed == 0) return;
            double cycle = path.cycle();
            double sign = Math.signum(speed);
            double ahead = sign * (partner.position() - s) / cycle;
            double gap = (ahead - Math.floor(ahead)) * cycle;
            double correction = sign * (cycle / 2 - gap) / 2;
            double rate = Math.abs(speed) / 2;
            partner.glide(correction, rate);
            glide(-correction, rate);
        }

        @Override
        public void tick(PonderScene scene) {
            super.tick(scene);
            if (path == null || !path.isValid()) return;
            s += speed;
            shift += Mth.clamp(shiftTarget - shift, -shiftRate, shiftRate);
            double at = position();
            Vec3 heading = path.heading(at);
            if (heading != null) yaw += Mth.wrapDegrees(RopewayContraptionEntity.headingDegrees(heading) - initialHeading - yaw);
            Vec3 offset = path.point(at).subtract(path.point(start)).add(0, ASSEMBLY_LIFT, 0);
            scene.resolveOptional(grip).ifPresent(e -> place(e, offset, yaw + 180));
            scene.resolveOptional(load).ifPresent(e -> place(e, offset, yaw));
            Vec3 current = clamp.add(path.point(at).subtract(path.point(start)));
            for (BlockPos pos : sheaves)
                if (scene.getWorld().getBlockEntity(pos) instanceof SheaveBlockEntity sheave) sheave.clampPassing(current);
        }

        private static void place(WorldSectionElement element, Vec3 offset, double yaw) {
            element.setAnimatedOffset(offset, false);
            element.setAnimatedRotation(new Vec3(0, yaw, 0), false);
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
