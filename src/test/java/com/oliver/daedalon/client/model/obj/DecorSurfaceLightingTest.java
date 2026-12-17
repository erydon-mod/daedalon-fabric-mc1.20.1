package com.oliver.daedalon.client.model.obj;

import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.LightType;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.function.ToIntBiFunction;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class DecorSurfaceLightingTest {
    private static final BlockPos ORIGIN = new BlockPos(-33, -17, -32);

    @Test
    void interpolatesBlockAndSkyLightIndependentlyAroundNegativeWorldPosition() {
        var lighting = new DecorSurfaceLighting(gradientView(new HashSet<>()), ORIGIN);

        assertEquals(LightmapTextureManager.pack(8, 3), lighting.lightAt(1.0F, 1.5F, -1.0F));
        assertEquals(LightmapTextureManager.pack(7, 7), lighting.lightAt(0.75F, 1.0F, 0.75F));

        int fractional = lighting.lightAt(0.625F, 0.75F, 0.5F);
        assertEquals(104, fractional & 0xFFFF, "Block light must retain 6.5 light levels");
        assertEquals(108, fractional >>> 16, "Sky light must retain 6.75 light levels");
    }

    @Test
    void samplesTallAndWideGeometryAcrossAnOwnerSectionBoundary() {
        var lighting = new DecorSurfaceLighting((type, pos) -> type == LightType.BLOCK
                ? pos.getY() - ORIGIN.getY() : 7 + pos.getX() - ORIGIN.getX(), ORIGIN);

        assertEquals(LightmapTextureManager.pack(6, 11), lighting.lightAt(4.5F, 6.5F, -3.5F));
        assertEquals(LightmapTextureManager.pack(5, 3), lighting.lightAt(-3.5F, 5.5F, 4.5F));
    }

    @Test
    void constantLightMatchesInterpolationEverywhereInsideTheBounds() {
        Box bounds = new Box(-.4, 1.14, -.4, 1.4, 2.12, 1.4);
        var uniform = new DecorSurfaceLighting((type, pos) -> type == LightType.BLOCK ? 4 : 15, ORIGIN);
        var gradient = new DecorSurfaceLighting(gradientView(new HashSet<>()), ORIGIN);

        assertEquals(LightmapTextureManager.pack(4, 15), uniform.uniformLight(bounds));
        assertEquals(uniform.lightAt(-.4F, 1.89F, .6F), uniform.uniformLight(bounds));
        assertEquals(-1, gradient.uniformLight(bounds));
    }

    @Test
    void readsEachChannelOncePerCellAcrossRepeatedVertices() {
        Set<LightQuery> queries = new HashSet<>();
        var lighting = new DecorSurfaceLighting(gradientView(queries), ORIGIN);

        lighting.lightAt(0.75F, 0.75F, 0.75F);
        lighting.lightAt(1.25F, 1.25F, 1.25F);
        assertEquals(16, queries.size(), "Eight interpolation corners with two light channels each");
    }

    @Test
    void appliesLocalLightToEachVertexAndKeepsHigherAuthoredChannels() {
        var lighting = new DecorSurfaceLighting(gradientView(new HashSet<>()), ORIGIN);
        int[] light = {LightmapTextureManager.pack(5, 0), 0, 0, LightmapTextureManager.pack(0, 10)};

        assertTrue(lighting.transform(quad(light, false)));
        assertArrayEquals(new int[]{
                LightmapTextureManager.pack(5, 7), LightmapTextureManager.pack(4, 7),
                LightmapTextureManager.pack(6, 7), LightmapTextureManager.pack(8, 10)
        }, light);
    }

    @Test
    void continuousShaftJoinKeepsOneBlockLightSampleDespiteDifferentOwnerBrightness() {
        ToIntBiFunction<LightType, BlockPos> light = (type, pos) -> type == LightType.SKY ? 6
                : pos.getY() == ORIGIN.getY() ? 12 : 4;
        var lower = new DecorSurfaceLighting(light, ORIGIN);
        var upper = new DecorSurfaceLighting(light, ORIGIN.up());
        int lowerTop = lower.lightAt(.5f, 1, .5f);
        int upperBottom = upper.lightAt(.5f, 0, .5f);
        assertEquals(LightmapTextureManager.pack(8, 6), lowerTop);
        assertEquals(lowerTop, upperBottom);

        int tag = ShaderTerrainNormalBridge.markSampledBlockLightObjQuad(ShaderTerrainNormalBridge.encodeObjTag(3));
        assertEquals(3, ShaderTerrainNormalBridge.decodeObjMaterialTag(tag));
        assertEquals(LightmapTextureManager.pack(8, 11), afterNativeShade(tag, lowerTop, LightmapTextureManager.pack(12, 11)));
        assertEquals(LightmapTextureManager.pack(8, 14), afterNativeShade(tag, upperBottom, LightmapTextureManager.pack(4, 14)));
    }

    @Test
    void metalFigureRetainsLightFalloffAboveABrightBaseAndNativeSky() {
        ToIntBiFunction<LightType, BlockPos> torch = (type, pos) -> type == LightType.SKY ? 6
                : 14 - (pos.getY() - ORIGIN.getY());
        int owner = LightmapTextureManager.pack(14, 11);
        for (boolean preserve : new boolean[]{false, true}) {
            var lighting = new DecorSurfaceLighting(torch, ORIGIN, preserve);
            int[] light = new int[4];
            var figure = quad(light, false, ShaderTerrainNormalBridge.encodeObjTag(3),
                    new float[]{.5f, 1.5f, 2.5f, 2.5f});
            assertTrue(lighting.transform(figure));
            assertEquals(3, ShaderTerrainNormalBridge.decodeObjMaterialTag(figure.tag()));
            assertEquals(preserve, ShaderTerrainNormalBridge.preservesBlockLight(figure.tag()));

            DecorSurfaceLighting.saveBlockChannel(figure);
            // Both Indigo and Indium take maxBrightness before returning from shadeQuad.
            Arrays.setAll(light, i -> DecorSurfaceLighting.brighter(light[i], owner));
            DecorSurfaceLighting.restoreBlockChannel(figure);
            assertArrayEquals(new int[]{owner, LightmapTextureManager.pack(preserve ? 13 : 14, 11),
                    LightmapTextureManager.pack(preserve ? 12 : 14, 11),
                    LightmapTextureManager.pack(preserve ? 12 : 14, 11)}, light);
        }
    }

    @Test
    void leavesEmissiveLightToTheRenderer() {
        var lighting = new DecorSurfaceLighting((type, pos) -> {
            throw new AssertionError("Emissive geometry should skip world light");
        }, ORIGIN);
        int[] light = new int[4];

        assertTrue(lighting.transform(quad(light, true)));
        assertArrayEquals(new int[4], light);
    }

    private static MutableQuadView quad(int[] light, boolean emissive) {
        return quad(light, emissive, 0);
    }

    private static int afterNativeShade(int tag, int sampled, int owner) {
        int[] light = {sampled, sampled, sampled, sampled};
        var quad = quad(light, false, tag);
        DecorSurfaceLighting.saveBlockChannel(quad);
        Arrays.fill(light, DecorSurfaceLighting.brighter(sampled, owner));
        DecorSurfaceLighting.restoreBlockChannel(quad);
        return light[0];
    }

    private static MutableQuadView quad(int[] light, boolean emissive, int tag) {
        return quad(light, emissive, tag, new float[]{.5f, .5f, .5f, .5f});
    }

    private static MutableQuadView quad(int[] light, boolean emissive, int initialTag, float[] y) {
        int[] tag = {initialTag};
        float[] x = {-1.5F, -0.5F, 0.5F, 1.5F};
        var material = (RenderMaterial) Proxy.newProxyInstance(RenderMaterial.class.getClassLoader(),
                new Class<?>[]{RenderMaterial.class}, (proxy, method, args) -> emissive);
        return (MutableQuadView) Proxy.newProxyInstance(MutableQuadView.class.getClassLoader(),
                new Class<?>[]{MutableQuadView.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "material" -> material;
                    case "tag" -> {
                        if (args == null) yield tag[0];
                        tag[0] = (int) args[0];
                        yield proxy;
                    }
                    case "x" -> x[(int) args[0]];
                    case "y" -> y[(int) args[0]];
                    case "z" -> 0.5F;
                    case "lightmap" -> {
                        int vertex = (int) args[0];
                        if (args.length == 1) yield light[vertex];
                        light[vertex] = (int) args[1];
                        yield proxy;
                    }
                    default -> throw new AssertionError("Unexpected quad operation: " + method.getName());
                });
    }

    private static ToIntBiFunction<LightType, BlockPos> gradientView(Set<LightQuery> queries) {
        return (type, cursor) -> {
            BlockPos position = cursor.toImmutable();
            assertTrue(queries.add(new LightQuery(type, position)), "Repeated light query at " + position);

            int x = position.getX() - ORIGIN.getX();
            int y = position.getY() - ORIGIN.getY();
            int z = position.getZ() - ORIGIN.getZ();
            return switch (type) {
                case BLOCK -> 6 + 2 * x + y;
                case SKY -> 7 - y + 2 * z;
            };
        };
    }

    private record LightQuery(LightType type, BlockPos position) { }
}
