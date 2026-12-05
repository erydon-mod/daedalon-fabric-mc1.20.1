package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.MonopterosBlock.Diameter;
import com.oliver.daedalon.client.model.obj.MonopterosSurfaceLighting.Side;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class MonopterosSurfaceLightingTest {
    @Test
    void oppositeRoofFacesKeepTheirOwnBlockLightAndShareTheSkyGradient() {
        var lighting = new DecorSurfaceLighting((type, pos) -> type == LightType.SKY ? 8
                : pos.getX() == 1 ? 12 : 3, BlockPos.ORIGIN);

        // At Y=2.5 the 6-m cavity separates the centres of X=1 and X=2.
        assertEquals(LightmapTextureManager.pack(12, 8), lighting.domeLightAt(Diameter.SIX, Side.INSIDE, 2, 2.5f, .5f));
        assertEquals(LightmapTextureManager.pack(3, 8), lighting.domeLightAt(Diameter.SIX, Side.OUTSIDE, 2, 2.5f, .5f));
        assertEquals(LightmapTextureManager.pack(12, 8), lighting.domeLightAt(Diameter.SIX, Side.INSIDE, 1.5f, 0, .5f));
    }

    @Test
    void undersideWithNoInnerCornerSamplesTowardsTheCavity() {
        var lighting = new DecorSurfaceLighting((type, pos) -> type == LightType.SKY ? 5
                : MonopterosSurfaceLighting.insideSample(Diameter.EIGHT, pos.getX(), pos.getY(), pos.getZ()) ? 11 : 1,
                BlockPos.ORIGIN);
        assertEquals(LightmapTextureManager.pack(11, 5), lighting.domeLightAt(Diameter.EIGHT, Side.INSIDE, 1.8f, 5, .5f));
        assertEquals(LightmapTextureManager.pack(1, 5), lighting.domeLightAt(Diameter.EIGHT, Side.OUTSIDE, 1.8f, 5, .5f));
    }

    @Test
    void surfaceNormalsIdentifyCrownEavesAndSlopedShell() {
        var diameter = Diameter.EIGHT;
        assertEquals(Side.OUTSIDE, MonopterosSurfaceLighting.surface(diameter, .5f, 5, .5f, 0, 1, 0));
        assertEquals(Side.INSIDE, MonopterosSurfaceLighting.surface(diameter, .5f, 4, .5f, 0, -1, 0));
        assertEquals(Side.INSIDE, MonopterosSurfaceLighting.surface(diameter, 4.4f, .2f, .5f, .1f, -.9f, 0));
        assertEquals(Side.OUTSIDE, MonopterosSurfaceLighting.surface(diameter, 3.8f, 3, .5f, .7f, .7f, 0));
        assertEquals(Side.INSIDE, MonopterosSurfaceLighting.surface(diameter, 3.8f, 3, .5f, -.7f, -.7f, 0));
    }

    @Test
    void rendererDoesNotRestoreTheOwnerBlockLightOrChangeOtherQuads() {
        int obj = ShaderTerrainNormalBridge.encodeObjTag(7);
        int roof = ShaderTerrainNormalBridge.markMonopterosObjQuad(obj);
        assertTrue(ShaderTerrainNormalBridge.isObjQuad(roof));
        assertEquals(7, ShaderTerrainNormalBridge.decodeObjMaterialTag(roof));

        int[] channels = {32, 8, 0, 17};
        var quad = quad(roof, channels);
        MonopterosSurfaceLighting.saveBlockChannel(quad);
        int sky = 0x00F00000;
        Arrays.fill(channels, sky | 208);
        MonopterosSurfaceLighting.restoreBlockChannel(quad);
        assertArrayEquals(new int[]{sky | 32, sky | 8, sky, sky | 17}, channels);

        var ordinary = quad(obj, channels);
        MonopterosSurfaceLighting.saveBlockChannel(ordinary);
        Arrays.fill(channels, sky | 208);
        MonopterosSurfaceLighting.restoreBlockChannel(ordinary);
        assertArrayEquals(new int[]{sky | 208, sky | 208, sky | 208, sky | 208}, channels);
    }

    private static MutableQuadView quad(int tag, int[] light) {
        return (MutableQuadView) Proxy.newProxyInstance(MutableQuadView.class.getClassLoader(),
                new Class<?>[]{MutableQuadView.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "tag" -> tag;
                    case "lightmap" -> {
                        int vertex = (int) args[0];
                        if (args.length == 1) yield light[vertex];
                        light[vertex] = (int) args[1];
                        yield proxy;
                    }
                    default -> throw new AssertionError("Unexpected quad operation: " + method.getName());
                });
    }
}
