package net.liukrast.ropeways.compat.earthplatform;

import com.mojang.logging.LogUtils;
import net.liukrast.compat.Compat;
import net.liukrast.ropeways.world.level.ropeway.CubicChunks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.reflect.Method;

@Compat("earthplatform")
public class EarthPlatformCompat {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String PACKAGE = "io.earthplatform.minecraft.cubic.";

    public EarthPlatformCompat() {
        try {
            ClassLoader loader = EarthPlatformCompat.class.getClassLoader();
            Method at = Class.forName(PACKAGE + "CubicLevel", false, loader).getMethod("at", Level.class, int.class, int.class);
            Method loadNow = Class.forName(PACKAGE + "ServerCubeWorld", false, loader).getMethod("loadNow", int.class, int.class, int.class);
            CubicChunks.register(new Cubes(at, loadNow));
        } catch (ReflectiveOperationException | LinkageError e) {
            LOGGER.warn("This version of Earth Platform is not supported, long cables may not work in its worlds", e);
        }
    }

    private record Cubes(Method at, Method loadNow) implements CubicChunks.Backend {
        @Nullable
        private Object cubes(Level level, BlockPos pos) {
            try {
                return at.invoke(null, level, pos.getX(), pos.getZ());
            } catch (ReflectiveOperationException e) {
                return null;
            }
        }

        @Override
        public boolean covers(Level level, BlockPos pos) {
            return cubes(level, pos) != null;
        }

        @Override
        public void load(ServerLevel level, BlockPos pos) {
            Object cubes = cubes(level, pos);
            if (!loadNow.getDeclaringClass().isInstance(cubes)) return;
            try {
                loadNow.invoke(cubes, pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
            } catch (ReflectiveOperationException e) {
                LOGGER.warn("Could not load the terrain around the wheel at {}", pos, e);
            }
        }
    }
}
