package net.liukrast.ropeways.client.ponder;

import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.registry.RopewaysItems;
import net.liukrast.ropeways.world.level.block.BullwheelBlock;
import net.liukrast.ropeways.world.level.block.entity.BullwheelBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.liukrast.ropeways.world.level.block.state.properties.BullwheelSize;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class BullwheelScenes {
    private BullwheelScenes() {}

    public static void rotation(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("bullwheel_rotation", "Transmitting rotation with Bullwheels");
        scene.configureBasePlate(1, 0, 15);
        scene.scaleSceneView(0.7f);
        scene.world().showSection(util.select().fromTo(1, 0, 0, 15, 0, 14), Direction.UP);
        scene.idle(10);

        BlockPos first = util.grid().at(5, 1, 4);
        BlockPos second = util.grid().at(5, 1, 10);
        BlockPos diagonal = util.grid().at(11, 1, 10);
        BlockPos tooHigh = second.above();
        Selection firstWheel = wheel(util, first);
        Selection secondWheel = wheel(util, second);
        Selection diagonalWheel = wheel(util, diagonal);
        Selection gearbox = util.select().position(5, 2, 4);
        Selection shafts = util.select().fromTo(1, 2, 4, 4, 2, 4);
        Selection belt = util.select().fromTo(0, 0, 4, 0, 2, 4);

        BlockState wheel = RopewaysBlocks.BULLWHEELS.get(DyeColor.YELLOW).get().defaultBlockState()
                .setValue(BullwheelBlock.AXIS, Direction.Axis.Y)
                .setValue(BullwheelBlock.SIZE, BullwheelSize.SMALL);
        double radius = BullwheelSize.SMALL.radius;
        ItemStack cable = new ItemStack(RopewaysItems.CABLE.get());

        scene.world().showSection(firstWheel, Direction.DOWN);
        scene.idle(15);
        scene.world().showSection(belt, Direction.EAST);
        scene.idle(5);
        scene.world().showSection(shafts, Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(gearbox, Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(belt.add(shafts).add(gearbox).add(util.select().position(first)), 32);
        scene.idle(20);

        scene.overlay().showText(80)
                .text("Bullwheels can transfer rotation through cables")
                .placeNearTarget()
                .pointAt(rim(first, radius));
        scene.idle(90);

        AABB source = BullwheelBlock.wheelBounds(first, wheel);
        AABB wrong = BullwheelBlock.wheelBounds(tooHigh, wheel);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "source", source, 90);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "target", wrong, 90);
        scene.overlay().showLine(PonderPalette.RED, rim(first, radius), rim(tooHigh, radius), 90);
        scene.overlay().showText(80)
                .text("Bullwheels must be at the same height")
                .colored(PonderPalette.RED)
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(rim(tooHigh, radius));
        scene.idle(100);

        AABB right = BullwheelBlock.wheelBounds(second, wheel);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "source", source, 50);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "target", right, 50);
        scene.overlay().showLine(PonderPalette.GREEN, rim(first, radius), rim(second, radius), 50);
        scene.idle(30);
        scene.world().showSection(secondWheel, Direction.DOWN);
        scene.idle(40);

        connect(scene, first, second, wheel, radius, cable);
        scene.idle(20);

        connect(scene, second, first, wheel, radius, cable);
        scene.idle(10);

        scene.world().setKineticSpeed(util.select().position(second), 32);
        scene.idle(10);
        scene.overlay().showText(80)
                .text("Rotation will be transmitted to the other Bullwheel")
                .placeNearTarget()
                .pointAt(rim(second, radius));
        scene.idle(100);

        scene.addKeyframe();
        disconnect(scene, util, first, second);
        scene.world().setKineticSpeed(util.select().position(second), 0);
        scene.world().hideSection(secondWheel, Direction.UP);
        scene.idle(20);
        scene.world().showSection(diagonalWheel, Direction.DOWN);
        scene.idle(20);

        connect(scene, first, diagonal, wheel, radius, cable);
        scene.idle(10);
        connect(scene, diagonal, first, wheel, radius, cable);
        scene.world().setKineticSpeed(util.select().position(diagonal), 32);
        scene.idle(10);
        scene.overlay().showText(80)
                .text("Connections can also be diagonal")
                .placeNearTarget()
                .pointAt(rim(diagonal, radius));
        scene.idle(100);

        disconnect(scene, util, first, diagonal);
        scene.world().setKineticSpeed(util.select().position(diagonal), 0);
        scene.idle(20);
        scene.world().showSection(secondWheel, Direction.DOWN);
        scene.idle(20);

        scene.overlay().showText(80)
                .text("A single circuit can connect more than two Bullwheels")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(rim(second, radius));
        scene.idle(90);

        connect(scene, first, second, wheel, radius, cable);
        scene.idle(10);
        connect(scene, second, diagonal, wheel, radius, cable);
        scene.idle(10);
        connect(scene, diagonal, first, wheel, radius, cable);
        scene.world().setKineticSpeed(util.select().position(second).add(util.select().position(diagonal)), 32);
        scene.idle(10);

        scene.overlay().showText(80)
                .text("Every Bullwheel in the circuit receives the rotation...")
                .placeNearTarget()
                .pointAt(rim(diagonal, radius));
        scene.idle(90);
        scene.overlay().showText(80)
                .text("...and the stress capacity of the source is shared between them")
                .placeNearTarget()
                .pointAt(rim(first, radius));
        scene.idle(100);

        ItemStack wrench = AllItems.WRENCH.asStack();
        scene.addKeyframe();
        for (int size : new int[]{4, 5}) {
            scene.overlay().showControls(rim(second, radius), Pointing.DOWN, 20).rightClick().withItem(wrench);
            scene.idle(10);
            for (BlockPos pos : new BlockPos[]{first, second, diagonal})
                scene.world().modifyBlockEntity(pos, BullwheelBlockEntity.class, be -> be.link.setRopeSize(size));
            scene.idle(20);
        }
        scene.overlay().showText(90)
                .text("Using a Wrench on a Bullwheel changes the thickness of the whole cable")
                .placeNearTarget()
                .pointAt(rim(second, radius));
        scene.idle(100);

        scene.overlay().showControls(rim(first, radius), Pointing.DOWN, 40).rightClick().whileSneaking().withItem(cable);
        scene.idle(10);
        unlink(scene, util, first, second);
        scene.world().setKineticSpeed(util.select().position(second).add(util.select().position(diagonal)), 0);
        scene.world().createItemEntity(rim(first, radius).add(0, 0.5, 0), new Vec3(0, 0.2, 0), cable.copyWithCount(3));
        scene.idle(10);
        scene.overlay().showText(90)
                .text("Sneak-click a Bullwheel while holding Cable to remove one of its cables")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(rim(first, radius));
        scene.idle(100);
        scene.overlay().showText(80)
                .text("Once the circuit is open, rotation is no longer transmitted")
                .placeNearTarget()
                .pointAt(rim(second, radius));
        scene.idle(90);
    }

    private static Selection wheel(SceneBuildingUtil util, BlockPos center) {
        return util.select().fromTo(center.getX() - 1, center.getY(), center.getZ() - 1, center.getX() + 1, center.getY(), center.getZ() + 1);
    }

    private static void disconnect(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos... wheels) {
        for (BlockPos pos : wheels)
            scene.world().modifyBlockEntityNBT(util.select().position(pos), BullwheelBlockEntity.class, nbt -> {
                nbt.remove("RopeNext");
                nbt.remove("RopePrev");
            });
    }

    private static void unlink(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos from, BlockPos to) {
        scene.world().modifyBlockEntityNBT(util.select().position(from), BullwheelBlockEntity.class, nbt -> nbt.remove("RopeNext"));
        scene.world().modifyBlockEntityNBT(util.select().position(to), BullwheelBlockEntity.class, nbt -> nbt.remove("RopePrev"));
    }

    private static void connect(CreateSceneBuilder scene, BlockPos from, BlockPos to, BlockState wheel, double radius, ItemStack cable) {
        scene.overlay().showControls(rim(from, radius), Pointing.DOWN, 30).rightClick().withItem(cable);
        scene.idle(10);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "source", BullwheelBlock.wheelBounds(from, wheel), 40);
        scene.idle(30);
        scene.overlay().showControls(rim(to, radius), Pointing.DOWN, 30).rightClick().withItem(cable);
        scene.idle(10);
        scene.world().modifyBlockEntity(from, BullwheelBlockEntity.class, be -> {
            RopeLinkBehaviour target = RopeLinkBehaviour.get(be.getLevel(), to);
            if (target != null) be.link.linkTo(target, 0);
        });
    }

    private static Vec3 rim(BlockPos pos, double radius) {
        return Vec3.atCenterOf(pos).add(-radius, 0, 0);
    }
}
