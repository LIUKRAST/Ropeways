package net.liukrast.ropeways.gametest;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.block.state.properties.CableGripMode;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3dc;

import java.util.UUID;

@PrefixGameTestTemplate(false)
public class SableRailGameTests {
    private static final class SableSite extends TransferRailGameTests.Site {
        SableSite(GameTestHelper helper, String name, int index) {
            super(helper, name, index);
            maxJolt = Double.MAX_VALUE;
        }

        @Override
        Vec3 position(UUID id) {
            SubLevelContainer container = SubLevelContainer.getContainer(level);
            SubLevel subLevel = container == null ? null : container.getSubLevel(id);
            if (subLevel == null || subLevel.isRemoved()) return null;
            Vector3dc position = subLevel.logicalPose().position();
            return new Vec3(position.x(), position.y(), position.z());
        }

        @Override
        void prepareGrip(CableGripBlockEntity grip) {
            if (BlockEntityBehaviour.get(grip, ScrollOptionBehaviour.TYPE) instanceof ScrollOptionBehaviour<?> mode) mode.setValue(CableGripMode.PHYSICS.ordinal());
        }

        void followed() {
            for (UUID id : cabins) {
                double s = rail().sOf(id, 0);
                if (!Double.isNaN(s)) {
                    double off = position(id).distanceTo(rail().path().point(s));
                    TransferRailGameTests.check(off < 3, "sub-level " + off + " blocks away from the rail");
                }
            }
        }
    }

    @GameTest(templateNamespace = "ropeways", template = "empty", timeoutTicks = 5000)
    public static void subLevelsRideTheRail(GameTestHelper helper) {
        SableSite site = new SableSite(helper, "sable", 20);
        TransferRailGameTests.start(helper, site, 32, new int[]{16, 28}, () -> {
            for (int x = 22; x <= 42; x += 10) site.wheel(x, -12);
        })
                .thenExecute(() -> {
                    site.gate(52, -2);
                    site.connect(64);
                    site.redstone(true);
                })
                .thenWaitUntil(site::ready)
                .thenExecuteFor(1500, () -> {
                    site.watch();
                    site.followed();
                })
                .thenExecute(() -> {
                    site.report();
                    for (UUID id : site.cabins) TransferRailGameTests.check(site.level.getEntity(id) == null, "not a sub-level");
                    TransferRailGameTests.check(site.entered >= 3 && site.left >= 3, "only " + site.entered + " entered and " + site.left + " left");
                    site.close();
                })
                .thenSucceed();
    }
}
