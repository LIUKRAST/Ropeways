package net.liukrast.ropeways.client.ponder;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.registry.RopewaysItems;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.liukrast.ropeways.world.level.block.entity.SheaveCurveBehaviour;
import net.liukrast.ropeways.world.level.block.state.properties.BullwheelSize;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveFacing;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveSize;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurve;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurveHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class SheaveScenes {
    private SheaveScenes() {}

    public static void guiding(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("sheave_guiding", "Guiding cables with Sheaves");
        scene.configureBasePlate(1, 0, 15);
        scene.scaleSceneView(0.7f);
        scene.world().showSection(util.select().fromTo(1, 0, 0, 15, 0, 14), Direction.UP);
        scene.idle(10);

        BlockPos lower = util.grid().at(5, 1, 2);
        BlockPos upper = util.grid().at(5, 3, 12);
        BlockPos rightLow = util.grid().at(7, 1, 5);
        BlockPos rightHigh = util.grid().at(7, 3, 9);
        BlockPos leftHigh = util.grid().at(3, 3, 9);
        BlockPos leftLow = util.grid().at(3, 1, 5);
        Selection lowerWheel = wheel(util, lower);
        Selection upperWheel = wheel(util, upper).add(util.select().fromTo(5, 1, 12, 5, 2, 12));
        Selection gearbox = util.select().position(5, 2, 2);
        Selection shafts = util.select().fromTo(1, 2, 2, 4, 2, 2);
        Selection belt = util.select().fromTo(0, 0, 2, 0, 2, 2);
        Selection firstPylon = util.select().fromTo(3, 1, 5, 7, 1, 5);
        Selection secondPylon = util.select().fromTo(3, 1, 9, 7, 3, 9);
        ItemStack cable = new ItemStack(RopewaysItems.CABLE.get());
        ItemStack sheave = new ItemStack(RopewaysBlocks.SHEAVE.get());
        double radius = BullwheelSize.SMALL.radius;
        clear(scene, util);

        scene.world().showSection(lowerWheel, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(belt, Direction.EAST);
        scene.idle(5);
        scene.world().showSection(shafts, Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(gearbox, Direction.DOWN);
        scene.idle(5);
        scene.world().setKineticSpeed(belt.add(shafts).add(gearbox).add(util.select().position(lower)), 32);
        scene.idle(10);
        scene.world().showSection(upperWheel, Direction.DOWN);
        scene.idle(20);

        scene.world().showSection(firstPylon, Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(80)
                .text("The first Sheave after a Bullwheel must be at the same height")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(top(leftLow));
        scene.idle(90);
        click(scene, Vec3.atCenterOf(lower).add(-radius, 0.3, 0), cable);
        click(scene, top(leftLow), cable);
        link(scene, lower, leftLow);
        scene.idle(20);

        scene.world().showSection(secondPylon, Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(80)
                .text("From here, the cable can climb freely")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(top(leftLow));
        scene.idle(90);
        click(scene, top(leftLow), cable);
        click(scene, top(leftHigh), cable);
        link(scene, leftLow, leftHigh);
        scene.idle(30);

        link(scene, leftHigh, upper);
        scene.idle(8);
        link(scene, upper, rightHigh);
        scene.idle(8);
        link(scene, rightHigh, rightLow);
        scene.idle(8);
        link(scene, rightLow, lower);
        scene.world().setKineticSpeed(util.select().position(upper), 32);
        scene.idle(80);

        scene.addKeyframe();
        unlink(scene, util, lower, rightLow, rightHigh, upper, leftHigh, leftLow);
        scene.world().setKineticSpeed(util.select().position(lower).add(util.select().position(upper)), 0);
        scene.world().hideSection(lowerWheel, Direction.UP);
        scene.world().hideSection(firstPylon, Direction.UP);
        scene.world().hideSection(secondPylon, Direction.UP);
        scene.idle(20);

        BlockPos driven = util.grid().at(12, 1, 2);
        Selection newShafts = util.select().fromTo(6, 2, 2, 11, 2, 2);
        Selection newGearbox = util.select().position(12, 2, 2);
        scene.world().setBlock(util.grid().at(5, 2, 2), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X), false);
        scene.world().setBlocks(newShafts, AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X), false);
        scene.world().setBlock(util.grid().at(12, 2, 2), AllBlocks.GEARBOX.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.Z), false);
        scene.world().showSection(wheel(util, driven), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(newShafts, Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(newGearbox, Direction.DOWN);
        scene.idle(5);
        scene.world().setKineticSpeed(gearbox.add(newShafts).add(newGearbox).add(util.select().position(driven)), 32);
        scene.idle(20);

        BlockPos eastHigh = util.grid().at(10, 3, 10);
        BlockPos eastLow = util.grid().at(14, 1, 5);
        BlockPos westLow = util.grid().at(10, 1, 5);
        BlockPos westHigh = util.grid().at(8, 3, 8);
        scene.world().showSection(util.select().fromTo(10, 1, 5, 14, 1, 5), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(8, 1, 8, 10, 3, 10), Direction.DOWN);
        scene.idle(20);

        scene.overlay().showText(70)
                .text("Sheaves can also bend the cable sideways")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(top(westHigh));
        scene.idle(80);

        scene.overlay().showText(60)
                .text("Right-click a Sheave while holding another Sheave...")
                .placeNearTarget()
                .pointAt(top(westHigh));
        click(scene, top(westHigh), sheave);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "curve_source", new AABB(westHigh), 120);
        scene.idle(40);
        scene.overlay().showText(60)
                .text("...then right-click the Sheave where the curve should end")
                .placeNearTarget()
                .pointAt(top(westLow));
        click(scene, top(westLow), sheave);
        List<Vec3> path = curvePath(westHigh, SheaveFacing.NORTH_WEST, westLow, SheaveFacing.WEST);
        for (int i = 1; i < path.size(); i++)
            scene.overlay().showLine(PonderPalette.GREEN, path.get(i - 1), path.get(i), 60);
        for (int i = 1; i < path.size() - 1; i++)
            scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "curve_wheel_" + i, new AABB(path.get(i), path.get(i)).inflate(0.2), 60);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "curve_target", new AABB(westLow), 60);
        scene.idle(50);
        curve(scene, westHigh, westLow, false);
        scene.idle(10);
        scene.overlay().showText(80)
                .text("The Sheaves in between are added automatically, forming a smooth curve")
                .placeNearTarget()
                .pointAt(path.get(path.size() / 2));
        scene.idle(90);

        scene.overlay().showText(90)
                .text("Metal Girders in the other hand build a girder support along the curve")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(top(eastLow));
        scene.idle(20);
        ItemStack girder = AllBlocks.METAL_GIRDER.asStack();
        scene.overlay().showControls(top(eastLow), Pointing.LEFT, 30).withItem(sheave);
        scene.idle(4);
        scene.overlay().showControls(top(eastLow), Pointing.RIGHT, 26).withItem(girder);
        scene.idle(30);
        scene.overlay().showControls(top(eastHigh), Pointing.LEFT, 30).withItem(sheave);
        scene.idle(4);
        scene.overlay().showControls(top(eastHigh), Pointing.RIGHT, 26).withItem(girder);
        scene.idle(20);
        curve(scene, eastLow, eastHigh, true);
        scene.idle(60);

        link(scene, upper, westHigh);
        scene.idle(8);
        link(scene, westLow, driven);
        scene.idle(8);
        link(scene, driven, eastLow);
        scene.idle(8);
        link(scene, eastHigh, upper);
        refresh(scene, westHigh, eastLow);
        scene.world().setKineticSpeed(util.select().position(upper), 32);
        scene.idle(100);
    }

    private static void clear(CreateSceneBuilder scene, SceneBuildingUtil util) {
        scene.world().modifyBlockEntityNBT(util.select().everywhere(), SmartBlockEntity.class, nbt -> {
            nbt.remove("RopeNext");
            nbt.remove("RopePrev");
            if (nbt.contains("SheaveCurves")) nbt.put("SheaveCurves", new ListTag());
            if (nbt.contains("SheaveCurveSources")) nbt.put("SheaveCurveSources", new ListTag());
        });
    }

    private static Selection wheel(SceneBuildingUtil util, BlockPos center) {
        return util.select().fromTo(center.getX() - 1, center.getY(), center.getZ() - 1, center.getX() + 1, center.getY(), center.getZ() + 1);
    }

    private static Vec3 top(BlockPos pos) {
        return Vec3.atCenterOf(pos).add(0, 0.5, 0);
    }

    private static void click(CreateSceneBuilder scene, Vec3 at, ItemStack item) {
        scene.overlay().showControls(at, Pointing.DOWN, 25).rightClick().withItem(item);
        scene.idle(30);
    }

    private static void link(CreateSceneBuilder scene, BlockPos from, BlockPos to) {
        scene.world().modifyBlockEntity(from, SmartBlockEntity.class, be -> {
            RopeLinkBehaviour source = RopeLinkBehaviour.get(be.getLevel(), from);
            RopeLinkBehaviour target = RopeLinkBehaviour.get(be.getLevel(), to);
            if (source != null && target != null) source.linkTo(target, 0);
        });
    }

    private static void curve(CreateSceneBuilder scene, BlockPos from, BlockPos to, boolean girder) {
        scene.world().modifyBlockEntity(from, SmartBlockEntity.class, be -> {
            var level = be.getLevel();
            SheaveCurveHandler.Attempt attempt = SheaveCurveHandler.attempt(level, from, to, level.getBlockState(to));
            SheaveCurveBehaviour source = SheaveCurveBehaviour.get(level, from);
            SheaveCurveBehaviour target = SheaveCurveBehaviour.get(level, to);
            RopeLinkBehaviour sourceLink = RopeLinkBehaviour.get(level, from);
            RopeLinkBehaviour targetLink = RopeLinkBehaviour.get(level, to);
            if (!attempt.valid() || source == null || target == null || sourceLink == null || targetLink == null) return;
            source.connect(target, attempt.shape(), 0, girder, 0);
            sourceLink.linkTo(targetLink, 0);
            RopeChains.invalidate();
        });
    }

    private static void refresh(CreateSceneBuilder scene, BlockPos... controllers) {
        for (BlockPos pos : controllers)
            scene.world().modifyBlockEntity(pos, SmartBlockEntity.class, be -> {
                SheaveCurveBehaviour.refresh(be.getLevel(), pos);
                RopeChains.invalidate();
            });
    }

    private static void unlink(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos... wheels) {
        for (BlockPos pos : wheels)
            scene.world().modifyBlockEntityNBT(util.select().position(pos), SmartBlockEntity.class, nbt -> {
                nbt.remove("RopeNext");
                nbt.remove("RopePrev");
            });
    }

    private static List<Vec3> curvePath(BlockPos from, SheaveFacing fromFacing, BlockPos to, SheaveFacing toFacing) {
        Vec3 a = Vec3.atCenterOf(from), b = Vec3.atCenterOf(to);
        double radius = SheaveSize.SMALL.ropeRadius();
        SheaveCurve.Result result = SheaveCurve.compute(a, fromFacing.vector(), radius, b, toFacing.vector(), radius, null, null);
        List<Vec3> path = new ArrayList<>();
        path.add(a);
        if (result.shape() != null) path.addAll(result.shape().centers());
        path.add(b);
        return path;
    }
}
