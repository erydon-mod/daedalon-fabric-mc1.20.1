package com.oliver.daedalon.client.glaux.model;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class GlauxHeadNormalsTest {
    private static final float[] PADDED = {
            0, 0, 0,   1, 0, 0,   .1f, .1f,
            1, 0, 0,   0, 1, 0,   .2f, .1f,
            0, 1, 0,   0, 0, 1,   .1f, .2f,
            0, 1, 0,   0, 0, 1,   .1f, .2f
    };

    @Test void customOrMissingCoreShadersKeepTheUnmodifiedDrawMode() {
        assertTrue(GlauxBlockEntityRenderer.stockCutout(path -> true));
        for (String suffix : List.of(".json", ".vsh", ".fsh", "light.glsl", "fog.glsl")) {
            assertFalse(GlauxBlockEntityRenderer.stockCutout(path -> !path.endsWith(suffix)));
        }
    }

    @Test void trianglePassRetainsCornerNormalsAndAtlasUvsAcrossFaces() {
        float[] data = Arrays.copyOf(PADDED, 64);
        System.arraycopy(PADDED, 0, data, 32, 32);
        data[32] += 2;
        List<Float> expected = new ArrayList<>();
        for (int i = 0; i < data.length; i += 32) {
            for (int j = 0; j < 24; j++) expected.add(data[i + j]);
        }
        assertEquals(expected, capture(data, true));
        expected.clear();
        for (float f : data) expected.add(f);
        assertEquals(expected, capture(data, false));
    }

    @Test void aRealFourthCornerInAnyLevelKeepsTheOriginalQuadPath() {
        var head = List.of(new GlauxHeadMeshes.Part("head", PADDED));
        assertTrue(new GlauxHeadMeshes(head, head, head).paddedTriangles());
        for (int component = 0; component < 8; component++) {
            float[] data = PADDED.clone();
            data[24 + component] += .5f;
            var replacement = List.of(head.get(0), new GlauxHeadMeshes.Part("feather_2", data));
            assertFalse(new GlauxHeadMeshes(replacement, head, head).paddedTriangles());
            assertFalse(new GlauxHeadMeshes(head, replacement, head).paddedTriangles());
            assertFalse(new GlauxHeadMeshes(head, head, replacement).paddedTriangles());
            List<Float> expected = new ArrayList<>();
            for (float f : data) expected.add(f);
            assertEquals(expected, capture(data, false));
        }
    }

    private static List<Float> capture(float[] data, boolean triangles) {
        List<Float> vertices = new ArrayList<>();
        var parts = List.of(new GlauxHeadMeshes.Part("head", data));
        boolean padded = new GlauxHeadMeshes(parts, parts, parts).paddedTriangles();
        VertexConsumer consumer = (VertexConsumer)Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),
                new Class<?>[]{VertexConsumer.class}, (proxy, method, args) -> {
                    assertEquals("vertex", method.getName());
                    assertEquals(14, args.length);
                    for (int i = 3; i <= 6; i++) assertEquals(1f, args[i]);
                    assertEquals(OverlayTexture.DEFAULT_UV, args[9]);
                    assertEquals(0xf000f0, args[10]);
                    // Compare against the source layout (position, normal, UV) in draw order.
                    for (int i : new int[]{0, 1, 2, 11, 12, 13, 7, 8}) vertices.add((Float)args[i]);
                    return null;
                });
        new GlauxBlockEntityRenderer(null).emit(consumer, data, null, 0xf000f0, padded, triangles);
        return vertices;
    }
}
