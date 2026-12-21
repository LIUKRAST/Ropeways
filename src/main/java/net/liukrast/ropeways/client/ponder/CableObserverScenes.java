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
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.CableObserverBlock;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class CableObserverScenes {
    private static final float RPM = 64;

    private CableObserverScenes() {}

    public static void observing(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cable_observer", "Detecting cable cars with the Cable Observer");
        scene.configureBasePlate(1, 0, 15);
        scene.scaleSceneView(0.5f);
        scene.setSceneOffsetY(-4);
        scene.addInstruction(ponder -> {
            var rotation = ponder.getTransform().yRotation;
            rotation.startWithValue(rotation.getChaseTarget() + 90);
        });

        BlockPos driver = util.grid().at(3, 4, 2);
        BlockPos station = util.grid().at(13, 4, 12);
        BlockPos observerPos = util.grid().at(5, 4, 2);
        BlockPos lampPos = util.grid().at(6, 4, 2);
        BlockPos gripPos = util.grid().at(5, 4, 6);
        Selection observer = util.select().position(observerPos);
        Selection lamp = util.select().position(lampPos);
        Selection grip = util.select().position(gripPos);
        Selection tanks = util.select().fromTo(5, 2, 6, 5, 3, 6);
        Selection kinetics = util.select().fromTo(0, 0, 2, 3, 3, 2)
                .add(util.select().position(driver))
                .add(util.select().position(station));
        Vec3 clamp = CableGripBlockEntity.clampPoint(gripPos);
        Vec3 observerTop = util.vector().topOf(observerPos);

        scene.world().setBlock(observerPos, RopewaysBlocks.CABLE_OBSERVER.get().defaultBlockState()
                .setValue(CableObserverBlock.AXIS, Direction.Axis.Z), false);
        scene.world().setBlock(lampPos, Blocks.REDSTONE_LAMP.defaultBlockState(), false);
        scene.world().showSection(util.select().fromTo(1, 0, 0, 15, 0, 14), Direction.UP);
        scene.idle(10);
        scene.addInstruction(ponder -> RopeChains.invalidate());
        scene.world().showSection(util.select().layersFrom(1).add(util.select().position(0, 0, 2))
                .substract(observer).substract(lamp).substract(grip).substract(tanks), Direction.DOWN);
        scene.idle(30);

        scene.world().setKineticSpeed(kinetics, RPM);
        scene.idle(20);

        scene.addKeyframe();
        scene.world().showSection(observer, Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(80)
                .text("The Cable Observer is placed on a cable")
                .placeNearTarget()
                .pointAt(observerTop);
        scene.idle(90);
        scene.world().modifyBlock(observerPos, state -> state.setValue(CableObserverBlock.ACTIVE, true), false);
        scene.idle(5);
        scene.overlay().showText(70)
                .text("Its lights turn on once it is placed correctly")
                .placeNearTarget()
                .pointAt(observerTop);
        scene.idle(80);

        scene.world().showSection(lamp, Direction.DOWN);
        scene.idle(10);
        ElementLink<WorldSectionElement> gripSection = scene.world().showIndependentSection(grip, Direction.DOWN);
        ElementLink<WorldSectionElement> load = scene.world().showIndependentSection(tanks, Direction.DOWN);
        scene.world().configureCenterOfRotation(gripSection, clamp);
        scene.world().configureCenterOfRotation(load, clamp);
        scene.idle(20);
        scene.overlay().showControls(Vec3.atCenterOf(gripPos).add(0, 0.5, 0), Pointing.DOWN, 30).rightClick().whileSneaking();
        scene.idle(10);
        scene.world().rotateSection(gripSection, 0, 180, 0, 10);
        scene.world().moveSection(gripSection, new Vec3(0, CableRide.ASSEMBLY_LIFT, 0), 10);
        scene.world().moveSection(load, new Vec3(0, CableRide.ASSEMBLY_LIFT, 0), 10);
        scene.idle(20);

        CableRide ride = new CableRide(gripSection, load, driver, clamp, RPM, null);
        scene.addInstruction(ride);
        scene.addInstruction(new Watch(ride, observerPos, lampPos));
        scene.addKeyframe();
        scene.overlay().showText(90)
                .text("It gives a redstone signal while a Cable Grip passes through it")
                .placeNearTarget()
                .pointAt(observerTop);
        scene.overlay().showOutline(PonderPalette.GREEN, "observer", observer, 90);
        scene.idle(240);

        scene.markAsFinished();
    }

    private static final class Watch extends TickingInstruction {
        private static final double REACH = 0.75;
        private static final int MIN_PULSE = 4;
        private final CableRide ride;
        private final BlockPos observer;
        private final BlockPos lamp;
        private int hold;

        Watch(CableRide ride, BlockPos observer, BlockPos lamp) {
            super(false, Integer.MAX_VALUE);
            this.ride = ride;
            this.observer = observer;
            this.lamp = lamp;
        }

        @Override
        protected void firstTick(PonderScene scene) {
            super.firstTick(scene);
            hold = 0;
        }

        @Override
        public void tick(PonderScene scene) {
            super.tick(scene);
            Vec3 at = ride.clampPosition();
            if (at != null && at.distanceTo(Vec3.atCenterOf(observer)) < REACH) hold = MIN_PULSE;
            else if (hold > 0) hold--;
            boolean powered = hold > 0;
            BlockState state = scene.getWorld().getBlockState(observer);
            if (!state.hasProperty(CableObserverBlock.POWERED) || state.getValue(CableObserverBlock.POWERED) == powered) return;
            scene.getWorld().setBlock(observer, state.setValue(CableObserverBlock.POWERED, powered), Block.UPDATE_CLIENTS);
            BlockState light = scene.getWorld().getBlockState(lamp);
            if (light.hasProperty(RedstoneLampBlock.LIT))
                scene.getWorld().setBlock(lamp, light.setValue(RedstoneLampBlock.LIT, powered), Block.UPDATE_CLIENTS);
            scene.forEach(WorldSectionElement.class, WorldSectionElement::queueRedraw);
        }
    }
}
