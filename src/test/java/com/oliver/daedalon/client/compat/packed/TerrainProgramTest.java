package com.oliver.daedalon.client.compat.packed;

import me.jellysquid.mods.sodium.client.gl.shader.ShaderConstants;
import me.jellysquid.mods.sodium.client.gl.shader.ShaderLoader;
import me.jellysquid.mods.sodium.client.gl.shader.ShaderParser;
import me.jellysquid.mods.sodium.client.render.chunk.shader.ChunkFogMode;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.oliver.daedalon.client.compat.packed.TerrainProgram.experimentalTerrainEnabled;
import static org.junit.jupiter.api.Assertions.*;

class TerrainProgramTest {
    @Test
    void exactStockSolidPairOnly() {
        var builder = ShaderConstants.builder();
        builder.addAll(ChunkFogMode.SMOOTH.getDefines());
        builder.add("USE_VERTEX_COMPRESSION");
        var constants = builder.build();
        String vertex = shader(constants, "vsh");
        String fragment = shader(constants, "fsh");
        assertEquals(ComplementaryTriangleProof.Pass.MAIN, TerrainProgram.classify(vertex, fragment, false));
        assertEquals(ComplementaryTriangleProof.Pass.UNKNOWN, TerrainProgram.classify(vertex + "\n// changed", fragment, false));
        assertEquals(ComplementaryTriangleProof.Pass.UNKNOWN, TerrainProgram.classify(vertex, fragment + "\n// changed", false));
        builder.add("USE_FRAGMENT_DISCARD");
        var cutout = builder.build();
        assertEquals(ComplementaryTriangleProof.Pass.UNKNOWN,
                TerrainProgram.classify(shader(cutout, "vsh"), shader(cutout, "fsh"), false));
    }

    private static String shader(ShaderConstants constants, String extension) {
        var id = new Identifier("sodium", "blocks/block_layer_opaque." + extension);
        return ShaderParser.parseShader(ShaderLoader.getShaderSource(id), constants);
    }

    @Test
    void instanceSettingRequiresAnExplicitTrue(@TempDir Path config) throws IOException {
        Path file = config.resolve("erydon-complementary.properties");
        assertFalse(experimentalTerrainEnabled(null, () -> config));
        Files.writeString(file, "experimentalTerrain=true\n");
        assertTrue(experimentalTerrainEnabled(null, () -> config));
        assertFalse(experimentalTerrainEnabled("false", () -> config));
        assertFalse(experimentalTerrainEnabled("unknown", () -> config));
        Files.writeString(file, "experimentalTerrain=yes\n");
        assertFalse(experimentalTerrainEnabled(null, () -> config));
        Files.writeString(file, "experimentalTerrain=true\ninvalid=\\uZZZZ\n");
        assertFalse(experimentalTerrainEnabled(null, () -> config));
    }

    @Test
    @ResourceLock(Resources.SYSTEM_PROPERTIES)
    void compactDrawVetoIsReadOnceBeforeAnyGlCall() throws Exception {
        String key = "daedalon.disable.compactTriangles";
        String previous = System.setProperty(key, "true");
        URL main = TerrainProgram.class.getProtectionDomain().getCodeSource().getLocation();
        // No LWJGL classes in this loader. Even the first GL query would fail.
        try (var isolated = new URLClassLoader(new URL[]{main}, ClassLoader.getPlatformClassLoader())) {
            Class<?> target = Class.forName(TerrainProgram.class.getName(), true, isolated);
            var permits = target.getMethod("permits", boolean.class);
            assertEquals(false, permits.invoke(null, false));
            System.clearProperty(key);
            assertEquals(false, permits.invoke(null, true));
        } finally {
            if (previous == null) System.clearProperty(key);
            else System.setProperty(key, previous);
        }
    }

    @Test
    void jvmOverrideWorksWithoutFabric() {
        assertTrue(experimentalTerrainEnabled("true", () -> fail("unnecessary config access")));
        assertFalse(experimentalTerrainEnabled(null, () -> { throw new IllegalStateException(); }));
        assertFalse(experimentalTerrainEnabled(null, () -> { throw new NoClassDefFoundError(); }));
    }
}
