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
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class CableGripScenes {
    private static final double ASSEMBLY_LIFT = CableRide.ASSEMBLY_LIFT;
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
        CableRide first = new CableRide(gripSection, load, driver, clamp, RPM, null);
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

        Vec3 stationSpeed = Vec3.atCenterOf(driver).add(0, 0.5, 0);
        scene.overlay().showControls(stationSpeed, Pointing.DOWN, 80).rightClick().withItem(AllItems.WRENCH.asStack());
        scene.overlay().showText(80)
                .text("The station speed can be changed in the Bullwheel settings, opened with a Wrench")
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
        scene.addInstruction(new CableRide(secondGrip, secondLoad, driver, clamp, RPM, first));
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

        scene.overlay().showControls(Vec3.atCenterOf(gripPos).add(0, 0.5, 0), Pointing.DOWN, 60).rightClick().withItem(AllItems.WRENCH.asStack());
        scene.overlay().showText(80)
                .text("Use a Wrench to change grip style settings")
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
}
