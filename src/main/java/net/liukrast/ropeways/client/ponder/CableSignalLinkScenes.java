package net.liukrast.ropeways.client.ponder;

import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.BullwheelBlock;
import net.liukrast.ropeways.world.level.block.CableSignalLinkBlock;
import net.liukrast.ropeways.world.level.block.entity.CableSignalLinkBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.BullwheelBlockEntity;
import net.liukrast.ropeways.world.level.block.state.properties.BullwheelSize;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CableSignalLinkScenes {
    private static final float RPM = 32;
    private static final Vec3 FIRST_SLOT = new Vec3(11 / 16d, 4.5 / 16d, 5 / 16d);
    private static final Vec3 SECOND_SLOT = new Vec3(5 / 16d, 4.5 / 16d, 5 / 16d);

    private CableSignalLinkScenes() {}

    public static void signalling(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cable_signal_link", "Sending signals along a line with Cable Signal Links");
        scene.configureBasePlate(1, 0, 15);
        scene.scaleSceneView(0.5f);
        scene.setSceneOffsetY(-4);
        scene.addInstruction(ponder -> {
            var rotation = ponder.getTransform().yRotation;
            rotation.startWithValue(rotation.getChaseTarget() + 90);
        });

        BlockPos driver = util.grid().at(3, 4, 2);
        BlockPos station = util.grid().at(13, 4, 12);
        BlockPos firstSheave = util.grid().at(1, 4, 7);
        BlockPos transmitterPos = util.grid().at(3, 5, 2);
        BlockPos powerPos = util.grid().at(2, 5, 2);
        BlockPos receiverPos = util.grid().at(13, 5, 12);
        BlockPos lampPos = util.grid().at(13, 5, 13);
        Selection transmitter = util.select().position(transmitterPos);
        Selection receiver = util.select().position(receiverPos);
        Selection power = util.select().position(powerPos);
        Selection lamp = util.select().position(lampPos);
        Selection cabin = util.select().fromTo(5, 2, 6, 5, 4, 6);
        Selection kinetics = util.select().fromTo(0, 0, 2, 3, 3, 2)
                .add(util.select().position(driver))
                .add(util.select().position(station));
        Vec3 transmitterTop = Vec3.atLowerCornerOf(transmitterPos).add(0.5, 4 / 16d, 0.5);
        Vec3 receiverTop = Vec3.atLowerCornerOf(receiverPos).add(0.5, 4 / 16d, 0.5);
        BlockState wheel = RopewaysBlocks.BULLWHEELS.get(DyeColor.YELLOW).get().defaultBlockState()
                .setValue(BullwheelBlock.AXIS, Direction.Axis.Y)
                .setValue(BullwheelBlock.SIZE, BullwheelSize.SMALL);

        scene.world().showSection(util.select().fromTo(1, 0, 0, 15, 0, 14), Direction.UP);
        scene.idle(10);
        scene.world().showSection(util.select().layersFrom(1).add(util.select().position(0, 0, 2))
                .substract(util.select().layersFrom(5)).substract(cabin), Direction.DOWN);
        scene.idle(30);
        scene.world().setKineticSpeed(kinetics, RPM);
        scene.idle(20);

        scene.world().showSection(transmitter, Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("Cable Signal Links work like Redstone Links, but they send their signal along a cable line")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(transmitterTop);
        scene.idle(100);

        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "wheel", BullwheelBlock.wheelBounds(driver, wheel), 80);
        scene.overlay().showText(80)
                .text("They have to be attached to a Bullwheel or a Sheave")
                .placeNearTarget()
                .pointAt(Vec3.atCenterOf(driver).add(1, 0.3, 0));
        scene.idle(90);

        BlockPos structurePos = util.grid().at(4, 4, 3);
        BlockPos extraPos = structurePos.above();
        Selection extra = util.select().position(extraPos);
        scene.world().showSection(extra, Direction.DOWN);
        scene.idle(10);
        scene.overlay().showOutline(PonderPalette.GREEN, "structure", util.select().position(structurePos), 70);
        scene.overlay().showText(70)
                .text("Any part of the Bullwheel works, not only its center")
                .placeNearTarget()
                .pointAt(Vec3.atLowerCornerOf(extraPos).add(0.5, 4 / 16d, 0.5));
        scene.idle(80);
        scene.world().hideSection(extra, Direction.UP);
        scene.idle(15);

        scene.world().showSection(receiver, Direction.DOWN);
        scene.idle(20);
        scene.overlay().showControls(receiverTop, Pointing.DOWN, 40).rightClick().whileSneaking();
        scene.idle(7);
        scene.world().modifyBlock(receiverPos, state -> state.cycle(CableSignalLinkBlock.RECEIVER), false);
        scene.idle(10);
        scene.overlay().showText(80)
                .text("Right-click while sneaking, or with a Wrench, to toggle receive mode")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(receiverTop);
        scene.idle(90);

        scene.addKeyframe();
        Vec3 transmitterFirst = Vec3.atLowerCornerOf(transmitterPos).add(FIRST_SLOT);
        Vec3 transmitterSecond = Vec3.atLowerCornerOf(transmitterPos).add(SECOND_SLOT);
        Vec3 receiverFirst = Vec3.atLowerCornerOf(receiverPos).add(FIRST_SLOT);
        Vec3 receiverSecond = Vec3.atLowerCornerOf(receiverPos).add(SECOND_SLOT);
        scene.overlay().showFilterSlotInput(transmitterFirst, Direction.UP, 80);
        scene.overlay().showFilterSlotInput(transmitterSecond, Direction.UP, 80);
        scene.overlay().showText(70)
                .text("Placing items in the two slots sets a Frequency")
                .placeNearTarget()
                .pointAt(transmitterFirst);
        scene.idle(30);
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack sapling = new ItemStack(Items.OAK_SAPLING);
        frequency(scene, transmitter, transmitterFirst, transmitterSecond, sapling, iron);
        scene.idle(30);
        scene.overlay().showFilterSlotInput(receiverFirst, Direction.UP, 60);
        scene.overlay().showFilterSlotInput(receiverSecond, Direction.UP, 60);
        scene.idle(10);
        frequency(scene, receiver, receiverFirst, receiverSecond, sapling, iron);
        scene.idle(30);

        scene.world().showSection(lamp, Direction.DOWN);
        scene.idle(20);

        scene.world().showSection(power, Direction.DOWN);
        scene.idle(10);
        scene.world().toggleRedstonePower(transmitter);
        scene.effects().indicateRedstone(powerPos);
        scene.idle(10);
        scene.world().toggleRedstonePower(receiver.add(lamp));
        scene.effects().indicateRedstone(receiverPos);
        scene.idle(10);
        scene.overlay().showText(90)
                .text("Receivers on the same line with the same Frequency give out the transmitted signal")
                .colored(PonderPalette.GREEN)
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(receiverTop);
        scene.idle(100);

        AABB between = new AABB(1, 1, 5, 11, 6, 15);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "between", between, 90);
        scene.overlay().showText(80)
                .text("Chunks in between don't need to be loaded")
                .colored(PonderPalette.RED)
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(between.getCenter());
        scene.idle(100);

        AABB driverArea = new AABB(2, 1, 1, 5, 6, 4);
        AABB stationArea = new AABB(12, 1, 11, 15, 6, 14);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "driver", driverArea, 90);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "station", stationArea, 90);
        scene.overlay().showText(80)
                .text("But the links still need to be loaded")
                .colored(PonderPalette.GREEN)
                .placeNearTarget()
                .pointAt(receiverTop);
        scene.idle(100);

        Vec3 wheelTop = Vec3.atCenterOf(driver).add(-1, 0.3, 0);
        scene.overlay().showControls(wheelTop, Pointing.DOWN, 40).rightClick().whileSneaking().withItem(AllItems.WRENCH.asStack());
        scene.idle(10);
        scene.world().modifyBlockEntityNBT(util.select().position(driver), BullwheelBlockEntity.class, nbt -> nbt.remove("RopeNext"));
        scene.world().modifyBlockEntityNBT(util.select().position(firstSheave), SheaveBlockEntity.class, nbt -> nbt.remove("RopePrev"));
        scene.world().setKineticSpeed(util.select().position(station), 0);
        scene.world().toggleRedstonePower(receiver.add(lamp));
        scene.idle(10);
        scene.overlay().showText(90)
                .text("If the cable is broken, the line is no longer connected and the signal is lost")
                .colored(PonderPalette.RED)
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(receiverTop);
        scene.idle(100);
        scene.markAsFinished();
    }

    private static void frequency(CreateSceneBuilder scene, Selection link, Vec3 firstSlot, Vec3 secondSlot, ItemStack first, ItemStack last) {
        scene.overlay().showControls(firstSlot, Pointing.DOWN, 30).withItem(first);
        scene.idle(7);
        scene.world().modifyBlockEntityNBT(link, CableSignalLinkBlockEntity.class,
                nbt -> nbt.put("FrequencyFirst", first.saveOptional(scene.world().getHolderLookupProvider())));
        scene.overlay().showControls(secondSlot, Pointing.UP, 30).withItem(last);
        scene.idle(7);
        scene.world().modifyBlockEntityNBT(link, CableSignalLinkBlockEntity.class,
                nbt -> nbt.put("FrequencyLast", last.saveOptional(scene.world().getHolderLookupProvider())));
    }
}
