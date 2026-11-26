package com.oliver.daedalon.client.compat.packed;

import org.lwjgl.opengl.GL;
import org.slf4j.LoggerFactory;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.opengl.GL40C;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.function.Consumer;

/** Only the reviewed final linked shader pairs may discard a duplicate vertex invocation. */
public final class TerrainProgram {
    static final boolean DEBUG = Boolean.getBoolean("daedalon.debug.packedTerrain");
    private static final String SHADOW_VERTEX =
            "c1484fed438aed3846f656e3abe19ee0a20654592184959112910f5118c0288f";
    private static final String SHADOW_FRAGMENT =
            "f9ca8162a1ab899efd306b2289f58d8caf6c949766ceaa48f324b01d75219657";
    private static final String MAIN_VERTEX =
            "0fcd3a6fb503e2debc119336641c2f7489bfcd3498c162c47cee7c4456de6a4b";
    private static final String MAIN_FRAGMENT =
            "b21c470bcdb7f7129b94f56ba93c44a3908d8b168e27beba944eb034f88f02e9";
    private static final String ORDINARY_FRAGMENT =
            "4680f85bf0ceb3e562f01f467e4ced04897f5caad9d797704f6976601957b4a6";
    private static final Map<Integer, TerrainProgram> PROGRAMS = new HashMap<>();
    private static final TerrainProgram UNKNOWN = new TerrainProgram(false, false, -1);
    private final boolean main, shadow;
    private final int entityUniform;
    private static final int[] POLYGON_MODE = new int[2];

    private TerrainProgram(boolean main, boolean shadow, int entityUniform) {
        this.main = main;
        this.shadow = shadow;
        this.entityUniform = entityUniform;
    }

    public static void invalidate() {
        PROGRAMS.clear();
    }

    public static boolean permits(boolean shadow) {
        int id = GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM);
        if (id == 0) return false;
        var program = PROGRAMS.computeIfAbsent(id, TerrainProgram::identify);
        if (!(shadow ? program.shadow : program.main)) return false;
        if (shadow && GL20C.glGetUniformi(id, program.entityUniform) == 50017) return false;
        // Degenerate triangles can still produce lines or points in these modes. Transform feedback
        // observes vertex invocations, and primitive restart can change triangle assembly.
        return filledPolygonMode(POLYGON_MODE, modes -> GL11C.glGetIntegerv(GL11C.GL_POLYGON_MODE, modes))
                && !GL11C.glIsEnabled(GL31C.GL_PRIMITIVE_RESTART)
                && !GL11C.glIsEnabled(GL30C.GL_RASTERIZER_DISCARD)
                && (GL.getCapabilities().OpenGL40 || GL.getCapabilities().GL_ARB_transform_feedback2)
                && !GL11C.glGetBoolean(GL40C.GL_TRANSFORM_FEEDBACK_BUFFER_ACTIVE);
    }

    static boolean filledPolygonMode(int[] modes, Consumer<int[]> query) {
        // Core contexts return one mode for both faces. Compatibility contexts return two.
        // A missing first result still fails closed.
        modes[0] = 0;
        modes[1] = GL11C.GL_FILL;
        query.accept(modes);
        return modes[0] == GL11C.GL_FILL && modes[1] == GL11C.GL_FILL;
    }

    private static TerrainProgram identify(int program) {
        if (GL20C.glGetProgrami(program, GL20C.GL_ATTACHED_SHADERS) != 2) return UNKNOWN;
        int[] shaders = new int[2];
        GL20C.glGetAttachedShaders(program, (int[]) null, shaders);
        String vertex = null, fragment = null;
        for (int shader : shaders) {
            int type = GL20C.glGetShaderi(shader, GL20C.GL_SHADER_TYPE);
            if (type == GL20C.GL_VERTEX_SHADER) vertex = hash(GL20C.glGetShaderSource(shader));
            if (type == GL20C.GL_FRAGMENT_SHADER) fragment = hash(GL20C.glGetShaderSource(shader));
        }
        if (DEBUG) {
            LoggerFactory.getLogger("Daedalon/PackedTerrain").info(
                    "Observed linked terrain shader pair {} {}", vertex, fragment);
        }
        if (SHADOW_VERTEX.equals(vertex) && SHADOW_FRAGMENT.equals(fragment)) {
            int uniform = GL20C.glGetUniformLocation(program, "entityId");
            if (uniform >= 0) return new TerrainProgram(false, true, uniform);
        }
        if (MAIN_VERTEX.equals(vertex)
                && (MAIN_FRAGMENT.equals(fragment) || ORDINARY_FRAGMENT.equals(fragment)))
            return new TerrainProgram(true, false, -1);
        return UNKNOWN;
    }

    private static String hash(String shader) {
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(shader.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
