package com.oliver.daedalon.client.model.obj;

import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.LightType;

import java.util.function.ToIntBiFunction;

/** Adds local block and sky light to the stone emitted from a fountain's single anchor. */
final class FountainSurfaceLighting implements RenderContext.QuadTransform {
    // Even across a section boundary, Sodium's terrain snapshot has a two-block halo.
    // The largest basin reaches its outer sample centers, and the raised rim stays below y=2.5.
    private static final int RADIUS = 2;
    private static final int MIN_Y = -1;
    private static final int DIAMETER = 2 * RADIUS + 1;

    private final ToIntBiFunction<LightType, BlockPos> readLight;
    private final BlockPos origin;
    private final BlockPos.Mutable cursor = new BlockPos.Mutable();
    private final short[] samples = new short[DIAMETER * (RADIUS - MIN_Y + 1) * DIAMETER];

    FountainSurfaceLighting(ToIntBiFunction<LightType, BlockPos> readLight, BlockPos origin) {
        this.readLight = readLight;
        this.origin = origin;
    }

    @Override
    public boolean transform(MutableQuadView quad) {
        for (int vertex = 0; vertex < 4; vertex++) {
            // The renderer combines this floor with its own lightmap and ambient shading.
            quad.lightmap(vertex, lightAt(quad.x(vertex), quad.y(vertex), quad.z(vertex)));
        }
        return true;
    }

    int lightAt(float x, float y, float z) {
        x = MathHelper.clamp(x - .5F, -RADIUS, RADIUS);
        y = MathHelper.clamp(y - .5F, MIN_Y, RADIUS);
        z = MathHelper.clamp(z - .5F, -RADIUS, RADIUS);
        int cellX = MathHelper.floor(x), cellY = MathHelper.floor(y), cellZ = MathHelper.floor(z);
        float fx = x - cellX, fy = y - cellY, fz = z - cellZ;
        float block = 0, sky = 0;
        for (int dx = 0; dx <= 1; dx++) {
            float xWeight = dx == 0 ? 1 - fx : fx;
            if (xWeight == 0) continue;
            for (int dy = 0; dy <= 1; dy++) {
                float xyWeight = xWeight * (dy == 0 ? 1 - fy : fy);
                if (xyWeight == 0) continue;
                for (int dz = 0; dz <= 1; dz++) {
                    float weight = xyWeight * (dz == 0 ? 1 - fz : fz);
                    if (weight == 0) continue;
                    int light = sample(cellX + dx, cellY + dy, cellZ + dz);
                    block += (light & 15) * weight;
                    sky += (light >> 4) * weight;
                }
            }
        }
        return Math.round(block * 16) | (Math.round(sky * 16) << 16);
    }

    private int sample(int x, int y, int z) {
        int index = ((y - MIN_Y) * DIAMETER + x + RADIUS) * DIAMETER + z + RADIUS;
        int light = samples[index] - 1;
        if (light < 0) {
            cursor.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
            light = readLight.applyAsInt(LightType.BLOCK, cursor)
                    | (readLight.applyAsInt(LightType.SKY, cursor) << 4);
            samples[index] = (short) (light + 1);
        }
        return light;
    }
}
