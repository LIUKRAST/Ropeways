package net.liukrast.ropeways.client.ponder;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.transmission.ClutchBlock;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.liukrast.ropeways.world.level.block.CableSwitchBlock;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class TransferRailScenes {
    private static final float CABLE_RPM = 24;
    private static final float WHEEL_RPM = 64;

    private TransferRailScenes() {}

    private static CreateSceneBuilder setup(SceneBuilder builder, String id, String title) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title(id, title);
        scene.configureBasePlate(0, 0, 21);
        scene.removeShadow();
        scene.scaleSceneView(0.5f);
        scene.setSceneOffsetY(-3);
        scene.addInstruction(ponder -> {
            var rotation = ponder.getTransform().yRotation;
            rotation.startWithValue(rotation.getChaseTarget() + 180);
        });
        return scene;
    }

    private static void say(CreateSceneBuilder scene, String text, Vec3 target, int duration) {
        scene.overlay().showText(duration).text(text).placeNearTarget().pointAt(target);
        scene.idle(duration + 10);
    }

    private static Selection cabin(SceneBuildingUtil util) {
        return util.select().fromTo(10, 2, 10, 10, 4, 10);
    }

    private static Selection loop(SceneBuildingUtil util, int z) {
        return util.select().fromTo(0, 1, z, 3, 5, z).add(util.select().position(17, 5, z));
    }

    private static TransferRide ride(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos exitDriver, List<BlockPos> nodes, @Nullable BlockPos comparator, double... starts) {
        BlockPos gripPos = util.grid().at(10, 4, 10);
        Vec3 clamp = CableGripBlockEntity.clampPoint(gripPos);
        List<TransferRide.Car> cars = new ArrayList<>();
        for (double start : starts) {
            ElementLink<WorldSectionElement> grip = scene.world().showIndependentSectionImmediately(util.select().position(gripPos));
            ElementLink<WorldSectionElement> load = scene.world().showIndependentSectionImmediately(util.select().fromTo(10, 2, 10, 10, 3, 10));
            scene.world().configureCenterOfRotation(grip, clamp);
            scene.world().configureCenterOfRotation(load, clamp);
            cars.add(new TransferRide.Car(grip, load, start));
        }
        TransferRide ride = new TransferRide(util.grid().at(3, 5, 12), exitDriver, nodes, clamp, cars, comparator);
        scene.addInstruction(ride);
        return ride;
    }

    private static void activate(CreateSceneBuilder scene, BlockPos gate) {
        scene.world().modifyBlock(gate, state -> state.setValue(CableSwitchBlock.ACTIVE, true), false);
    }

    private static void power(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos gate) {
        scene.world().setBlock(gate.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), false);
        scene.world().showSection(util.select().position(gate.above()), Direction.DOWN);
        scene.idle(15);
        scene.world().modifyBlock(gate, state -> state.setValue(CableSwitchBlock.POWERED, true), false);
        scene.effects().indicateRedstone(gate.above());
    }

    public static void switching(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = setup(builder, "cable_switch", "Moving cable cars off the cable");
        BlockPos start = util.grid().at(4, 5, 10), end = util.grid().at(16, 5, 10);
        BlockPos first = util.grid().at(8, 5, 6), second = util.grid().at(12, 5, 6);
        List<BlockPos> nodes = List.of(start, first, second, end);
        Selection wheels = util.select().fromTo(8, 5, 6, 12, 5, 6);
        Selection drive = util.select().fromTo(8, 1, 0, 12, 5, 5);

        scene.world().showSection(util.select().layer(0), Direction.UP);
        scene.idle(10);
        scene.addInstruction(ponder -> RopeChains.invalidate());
        scene.world().showSection(util.select().layersFrom(1).substract(cabin(util)).substract(wheels).substract(drive)
                .substract(util.select().position(start)).substract(util.select().position(end)), Direction.DOWN);
        scene.idle(25);
        TransferRide ride = ride(scene, util, util.grid().at(3, 5, 12), nodes, null, 12, -9);
        scene.world().setKineticSpeed(loop(util, 12), -CABLE_RPM);
        scene.idle(30);

        scene.addKeyframe();
        scene.world().showSection(util.select().position(start), Direction.DOWN);
        scene.idle(15);
        activate(scene, start);
        say(scene, "The Cable Switch is placed on a cable, where cable cars should leave it", util.vector().topOf(start), 80);
        scene.world().showSection(util.select().position(end), Direction.DOWN);
        scene.idle(15);
        activate(scene, end);
        say(scene, "A second one goes where they should come back", util.vector().topOf(end), 70);
        scene.world().showSection(drive, Direction.SOUTH);
        scene.idle(5);
        scene.world().showSection(wheels, Direction.DOWN);
        scene.idle(15);
        say(scene, "Transfer Wheels carry the cable cars in between", util.vector().topOf(first), 70);

        scene.addKeyframe();
        ItemStack item = AllBlocks.GANTRY_SHAFT.asStack();
        scene.overlay().showText(130).text("Connect them with Gantry Shafts").placeNearTarget().pointAt(util.vector().topOf(first));
        for (int i = 0; i < nodes.size(); i++) {
            BlockPos node = nodes.get(i);
            int count = i + 1;
            scene.overlay().showControls(util.vector().topOf(node), Pointing.DOWN, 25).rightClick().withItem(item);
            scene.overlay().showOutline(PonderPalette.GREEN, "node" + i, util.select().position(node), 30);
            scene.idle(8);
            scene.addInstruction(ponder -> ride.link(count));
            scene.idle(27);
        }
        scene.world().setKineticSpeed(drive.copy().add(wheels), WHEEL_RPM);
        scene.idle(10);
        say(scene, "Rotating wheels turn the shaft, which carries cable cars along", util.vector().centerOf(first), 80);

        scene.addKeyframe();
        say(scene, "Without a redstone signal, cable cars stay on the cable", util.vector().topOf(start), 100);
        scene.idle(125);

        scene.addKeyframe();
        power(scene, util, start);
        say(scene, "With a signal, cable cars move onto the rail", util.vector().topOf(start), 90);
        say(scene, "The faster the wheels rotate, the faster cable cars travel", util.vector().topOf(second), 80);
        say(scene, "At the end, they wait for a free space and join the cable at its speed", util.vector().topOf(end), 90);
        scene.idle(120);
        scene.markAsFinished();
    }

    public static void changingCable(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = setup(builder, "cable_switch_lines", "Moving cable cars to another cable");
        BlockPos start = util.grid().at(4, 5, 10), end = util.grid().at(16, 5, 6), wheel = util.grid().at(10, 5, 8);
        List<BlockPos> nodes = List.of(start, wheel, end);

        scene.world().showSection(util.select().layer(0), Direction.UP);
        scene.idle(10);
        scene.addInstruction(ponder -> RopeChains.invalidate());
        scene.world().showSection(util.select().layersFrom(1).substract(cabin(util)), Direction.DOWN);
        scene.idle(25);
        activate(scene, start);
        activate(scene, end);
        TransferRide ride = ride(scene, util, util.grid().at(3, 5, 4), nodes, null, 7, -9);
        scene.addInstruction(ponder -> ride.link(nodes.size()));
        scene.world().setKineticSpeed(loop(util, 12), -CABLE_RPM);
        scene.world().setKineticSpeed(loop(util, 4), CABLE_RPM);
        scene.world().setKineticSpeed(util.select().fromTo(10, 1, 0, 10, 5, 8), WHEEL_RPM);
        scene.idle(20);

        scene.addKeyframe();
        say(scene, "A rail can also end on a different cable", util.vector().topOf(end), 70);
        scene.overlay().showBigLine(PonderPalette.GREEN, new Vec3(5, 6.1, 10.5), new Vec3(15, 6.1, 10.5), 90);
        scene.overlay().showBigLine(PonderPalette.GREEN, new Vec3(5, 6.1, 6.5), new Vec3(15, 6.1, 6.5), 90);
        say(scene, "Both cables must move in the direction of the rail", util.vector().topOf(wheel), 90);

        scene.addKeyframe();
        power(scene, util, start);
        scene.idle(180);
        say(scene, "Cable cars then keep travelling on the second cable", util.vector().topOf(end), 90);
        scene.idle(120);
        scene.markAsFinished();
    }

    public static void holding(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = setup(builder, "transfer_wheel", "Stopping cable cars with Transfer Wheels");
        BlockPos start = util.grid().at(4, 5, 10), end = util.grid().at(16, 5, 10);
        BlockPos first = util.grid().at(8, 5, 6), second = util.grid().at(12, 5, 6);
        BlockPos clutch = util.grid().at(12, 5, 5), comparator = util.grid().at(12, 5, 7);
        List<BlockPos> nodes = List.of(start, first, second, end);
        Selection drive = util.select().fromTo(8, 1, 0, 12, 5, 6);
        Selection held = util.select().position(second);
        Selection reader = util.select().fromTo(12, 1, 7, 12, 5, 8);
        Selection signal = util.select().position(clutch.above());

        scene.world().setBlock(start.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), false);
        scene.world().modifyBlock(start, state -> state.setValue(CableSwitchBlock.POWERED, true).setValue(CableSwitchBlock.ACTIVE, true), false);
        activate(scene, end);
        scene.world().showSection(util.select().layer(0), Direction.UP);
        scene.idle(10);
        scene.addInstruction(ponder -> RopeChains.invalidate());
        scene.world().showSection(util.select().layersFrom(1).substract(cabin(util)).substract(reader).substract(signal), Direction.DOWN);
        scene.idle(25);
        TransferRide ride = ride(scene, util, util.grid().at(3, 5, 12), nodes, comparator, 7, -14);
        scene.addInstruction(ponder -> ride.link(nodes.size()));
        scene.world().setKineticSpeed(loop(util, 12), -CABLE_RPM);
        scene.world().setKineticSpeed(drive, WHEEL_RPM);
        scene.idle(20);

        scene.addKeyframe();
        say(scene, "Transfer Wheels move cable cars at the speed of their shaft", util.vector().topOf(first), 80);

        scene.addKeyframe();
        scene.world().setBlock(clutch.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), false);
        scene.world().showSection(signal, Direction.DOWN);
        scene.idle(15);
        scene.world().modifyBlock(clutch, state -> state.setValue(ClutchBlock.POWERED, true), false);
        scene.effects().indicateRedstone(clutch.above());
        scene.world().setKineticSpeed(held, 0);
        scene.overlay().showOutline(PonderPalette.RED, "held", held, 90);
        say(scene, "A wheel that isn't rotating holds the next cable car under it", util.vector().topOf(second), 90);
        scene.idle(80);
        say(scene, "The others queue behind it", util.vector().topOf(first), 70);
        scene.idle(40);

        scene.addKeyframe();
        scene.world().showSection(reader, Direction.DOWN);
        scene.idle(20);
        say(scene, "Comparators give a signal while a cable car is under the wheel", util.vector().topOf(comparator), 90);

        scene.addKeyframe();
        scene.world().hideSection(signal, Direction.UP);
        scene.idle(15);
        scene.world().modifyBlock(clutch, state -> state.setValue(ClutchBlock.POWERED, false), false);
        scene.world().setKineticSpeed(held, WHEEL_RPM);
        say(scene, "When the wheel rotates again, cable cars leave", util.vector().topOf(second), 80);
        scene.idle(120);
        scene.markAsFinished();
    }
}
