package net.liukrast.ropeways.client.ponder;

import net.liukrast.ropeways.RopewaysConfig;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonTurretBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class SnowCannonScenes {
    private static final int SPEED = 16;

    private SnowCannonScenes() {}

    public static void snowCannon(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("snow_cannon", "Making snow with Snow Cannons");
        scene.configureBasePlate(0, 0, 7);

        BlockPos cannon = util.grid().at(3, 2, 5);
        BlockPos stand = util.grid().at(3, 1, 5);
        BlockPos pump = util.grid().at(6, 1, 5);
        BlockPos target = util.grid().at(2, 0, 1);
        Selection cannonSel = util.select().position(cannon);
        Selection standSel = util.select().position(stand);
        Selection lowerCog = util.select().position(3, 1, 6);
        Selection upperCog = util.select().position(3, 2, 6);
        Selection driveBelt = util.select().fromTo(3, 0, 7, 3, 1, 7);
        Selection pumpBelt = util.select().fromTo(7, 0, 4, 7, 1, 4);
        Selection pumpCog = util.select().position(6, 1, 4);
        Selection pipes = util.select().fromTo(7, 0, 5, 7, 1, 5)
                .add(util.select().fromTo(4, 1, 5, 6, 1, 5))
                .add(util.select().position(4, 2, 5));
        Selection field = util.select().fromTo(0, 1, 0, 6, 3, 4);

        scene.world().setKineticSpeed(util.select().everywhere(), 0);
        scene.world().showSection(util.select().fromTo(0, 0, 0, 6, 0, 6), Direction.UP);
        scene.idle(10);
        scene.world().showSection(driveBelt.add(pumpBelt), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(lowerCog.add(upperCog).add(pumpCog), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(pipes, Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(standSel, Direction.DOWN);
        scene.idle(5);
        scene.world().setKineticSpeed(driveBelt.add(pumpBelt).add(lowerCog).add(pumpCog), SPEED);
        scene.world().setKineticSpeed(upperCog.add(util.select().position(pump)), -SPEED);
        scene.idle(15);
        scene.world().showSection(cannonSel.add(field), Direction.DOWN);
        scene.world().setKineticSpeed(cannonSel, -SPEED);
        scene.idle(20);

        scene.overlay().showText(70)
                .text("Snow Cannons can produce snow...")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(cannon));
        scene.idle(80);

        scene.overlay().showText(70)
                .text("...as long as they are given rotation and water...")
                .placeNearTarget()
                .pointAt(util.vector().centerOf(pump));
        scene.idle(80);

        scene.world().modifyBlockEntity(cannon, SnowCannonBlockEntity.class, SnowCannonScenes::fill);
        scene.addInstruction(new SnowShotsInstruction(cannon, 300, 2));
        scene.overlay().showText(70)
                .text("...then they start shooting snow in front of them")
                .placeNearTarget()
                .pointAt(util.vector().blockSurface(cannon, Direction.NORTH));
        scene.idle(150);

        scene.overlay().showText(80)
                .text("Snow that piles up too steeply settles on its own")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(util.grid().at(3, 1, 2)));
        scene.idle(150);

        scene.addKeyframe();
        scene.world().setKineticSpeed(cannonSel, 0);
        scene.world().hideSection(cannonSel, Direction.UP);
        scene.world().hideSection(upperCog, Direction.UP);
        scene.idle(15);
        scene.world().hideSection(standSel, Direction.UP);
        scene.idle(15);
        scene.world().setBlock(stand, AllBlocks.GEARBOX.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X), false);
        scene.world().showSection(standSel, Direction.DOWN);
        scene.world().setKineticSpeed(standSel, SPEED);
        scene.idle(20);

        ItemStack turret = new ItemStack(RopewaysBlocks.SNOW_CANNON_TURRET.get());
        scene.overlay().showText(80)
                .text("A Snow Cannon Turret aims at a target instead. Sneak and right click a block to select it")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(target));
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(target), Pointing.DOWN, 40).rightClick().whileSneaking().withItem(turret);
        scene.idle(15);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.OUTPUT, "target", new AABB(target), 220);
        scene.idle(70);

        scene.overlay().showText(80)
                .text("Then place the turret: the arc shows where the snow will fly")
                .placeNearTarget()
                .pointAt(util.vector().topOf(cannon));
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "placement", new AABB(cannon), 80);
        scene.addInstruction(new TargetArcInstruction(cannon, target, PonderPalette.GREEN.getColor(), 80));
        scene.idle(50);
        scene.overlay().showControls(util.vector().topOf(stand), Pointing.DOWN, 30).rightClick().withItem(turret);
        scene.idle(35);

        scene.world().setBlock(cannon, RopewaysBlocks.SNOW_CANNON_TURRET.get().defaultBlockState(), false);
        scene.world().modifyBlockEntity(cannon, SnowCannonTurretBlockEntity.class, be -> be.setTarget(target));
        scene.world().showSection(cannonSel, Direction.DOWN);
        scene.world().setKineticSpeed(cannonSel, SPEED);
        scene.idle(20);

        scene.world().modifyBlockEntity(cannon, SnowCannonTurretBlockEntity.class, SnowCannonScenes::fill);
        scene.addInstruction(new SnowShotsInstruction(cannon, 200, 2));
        scene.overlay().showText(90)
                .text("It turns towards the target and spreads snow around it, as long as its rotation is fast enough to reach it")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(cannon));
        scene.idle(110);

        scene.overlay().showText(80)
                .text("Right click an existing turret while holding a turret with a new target to aim it again")
                .placeNearTarget()
                .pointAt(util.vector().topOf(cannon));
        scene.idle(90);
    }

    private static void fill(SnowCannonBlockEntity be) {
        be.getFluidHandler().fill(new FluidStack(Fluids.WATER, RopewaysConfig.snowCannonTank()), IFluidHandler.FluidAction.EXECUTE);
    }
}
