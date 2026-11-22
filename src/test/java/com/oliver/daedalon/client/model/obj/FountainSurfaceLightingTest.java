package com.oliver.daedalon.client.model.obj;

import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.Set;
import java.util.function.ToIntBiFunction;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class FountainSurfaceLightingTest {
    private static final BlockPos ORIGIN = new BlockPos(-37, -23, -19);

    @Test
    void interpolatesBlockAndSkyLightIndependentlyAroundNegativeWorldPosition() {
        var lighting = new FountainSurfaceLighting(gradientView(new HashSet<>()), ORIGIN);

        assertEquals(LightmapTextureManager.pack(8, 3), lighting.lightAt(1.0F, 1.5F, -1.0F));
        assertEquals(LightmapTextureManager.pack(7, 7), lighting.lightAt(0.75F, 1.0F, 0.75F));

        int fractional = lighting.lightAt(0.625F, 0.75F, 0.5F);
        assertEquals(104, fractional & 0xFFFF, "Block light must retain 6.5 light levels");
        assertEquals(108, fractional >>> 16, "Sky light must retain 6.75 light levels");
    }

    @Test
    void clampsSamplesToReachableRenderRegion() {
        var lighting = new FountainSurfaceLighting(gradientView(new HashSet<>()), ORIGIN);

        assertEquals(LightmapTextureManager.pack(12, 1), lighting.lightAt(3.0F, 3.0F, -2.0F));
        assertEquals(LightmapTextureManager.pack(1, 12), lighting.lightAt(-2.0F, -1.0F, 3.0F));
    }

    @Test
    void readsEachChannelOncePerCellAcrossRepeatedVertices() {
        Set<LightQuery> queries = new HashSet<>();
        var lighting = new FountainSurfaceLighting(gradientView(queries), ORIGIN);

        lighting.lightAt(0.75F, 0.75F, 0.75F);
        lighting.lightAt(1.25F, 1.25F, 1.25F);

        assertEquals(16, queries.size(), "Eight interpolation corners with two light channels each");
    }

    @Test
    void appliesTheLocalLightToEachVertex() {
        var lighting = new FountainSurfaceLighting(gradientView(new HashSet<>()), ORIGIN);
        float[] x = {-1.5F, -0.5F, 0.5F, 1.5F};
        int[] light = new int[4];
        var quad = (MutableQuadView) Proxy.newProxyInstance(MutableQuadView.class.getClassLoader(),
                new Class<?>[]{MutableQuadView.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "x" -> x[(int) args[0]];
                    case "y", "z" -> 0.5F;
                    case "lightmap" -> {
                        int vertex = (int) args[0];
                        if (args.length == 1) {
                            yield light[vertex];
                        }
                        light[vertex] = (int) args[1];
                        yield proxy;
                    }
                    default -> throw new AssertionError("Unexpected quad operation: " + method.getName());
                });

        assertTrue(lighting.transform(quad));
        assertArrayEquals(new int[]{
                LightmapTextureManager.pack(2, 7), LightmapTextureManager.pack(4, 7),
                LightmapTextureManager.pack(6, 7), LightmapTextureManager.pack(8, 7)
        }, light);
    }

    private static ToIntBiFunction<LightType, BlockPos> gradientView(Set<LightQuery> queries) {
        return (type, cursor) -> {
            BlockPos position = cursor.toImmutable();
            assertTrue(queries.add(new LightQuery(type, position)), "Repeated light query at " + position);

            int x = position.getX() - ORIGIN.getX();
            int y = position.getY() - ORIGIN.getY();
            int z = position.getZ() - ORIGIN.getZ();
            assertTrue(x >= -2 && x <= 2 && y >= -1 && y <= 2 && z >= -2 && z <= 2,
                    "Light sampled outside the render region at " + position);
            return switch (type) {
                case BLOCK -> 6 + 2 * x + y;
                case SKY -> 7 - y + 2 * z;
            };
        };
    }

    private record LightQuery(LightType type, BlockPos position) { }
}
