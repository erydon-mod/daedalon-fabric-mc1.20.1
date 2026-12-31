package com.oliver.daedalon.client.glaux.model;

import com.oliver.daedalon.client.glaux.GlauxVisuals;
import com.oliver.daedalon.client.model.obj.DecorSurfaceLighting;
import com.oliver.daedalon.glaux.GlauxBlock;
import com.oliver.daedalon.glaux.GlauxBlockEntity;
import me.jellysquid.mods.sodium.client.render.vertex.buffer.SodiumBufferBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.irisshaders.batchedentityrendering.impl.BlendingStateHolder;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Optional;
import java.util.function.Predicate;

/** Static body is chunk geometry. Only the cached head is emitted each frame. */
public final class GlauxBlockEntityRenderer implements BlockEntityRenderer<GlauxBlockEntity> {
    private static final net.minecraft.util.math.Box HEAD_LIGHT_BOUNDS = GlauxBlockEntity.HEAD_RENDER_BOUNDS.expand(.5);
    private static final class Layers {
        static final RenderLayer QUADS = RenderLayer.getEntityCutoutNoCull(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE);
        static final RenderLayer TRIANGLES = matches("iris", "1.7.6+mc1.20.1") && matches("sodium", "0.5.13+mc1.20.1")
                ? IrisHead.triangles(QUADS) : null;

        private static boolean matches(String id, String version) {
            return FabricLoader.getInstance().getModContainer(id).map(mod ->
                    version.equals(mod.getMetadata().getVersion().getFriendlyString())).orElse(false);
        }
    }

    // Link optional renderer classes only on the reviewed pair. Iris flattens quad normals
    // but derives a tangent from each supplied corner normal for TRIANGLES.
    private static final class IrisHead {
        static RenderLayer triangles(RenderLayer base) {
            if (!(base instanceof BlendingStateHolder original)) return null;
            RenderLayer layer = new RenderLayer("daedalon_glaux_head", base.getVertexFormat(),
                    VertexFormat.DrawMode.TRIANGLES, base.getExpectedBufferSize(), base.hasCrumbling(),
                    false, base::startDrawing, base::endDrawing) {
                @Override public Optional<RenderLayer> getAffectedOutline() { return base.getAffectedOutline(); }
            };
            // Preserve the cutout batch. Custom layers otherwise default to transparent in Iris.
            ((BlendingStateHolder)layer).setTransparencyType(original.getTransparencyType());
            return layer;
        }

        static boolean colorPass(boolean vanillaShader) {
            IrisApi iris = IrisApi.getInstance();
            return !iris.isRenderingShadowPass() && (iris.isShaderPackInUse() || vanillaShader);
        }

        static boolean direct(VertexConsumer out) {
            return out instanceof BufferBuilder || out instanceof SodiumBufferBuilder;
        }
    }

    // Reloading models replaces the atlas-bound head meshes. Check the stock program
    // once per reload, never speculating about vertex IDs in replacement shaders.
    private GlauxHeadMeshes checkedMeshes;
    private boolean vanillaShader;

    static boolean stockCutout(Predicate<String> vanilla) {
        String program = "shaders/core/rendertype_entity_cutout_no_cull";
        return vanilla.test(program + ".json") && vanilla.test(program + ".vsh")
                && vanilla.test(program + ".fsh") && vanilla.test("shaders/include/fog.glsl")
                && vanilla.test("shaders/include/light.glsl");
    }

    private boolean vanillaShader(MinecraftClient client, GlauxHeadMeshes meshes) {
        if (checkedMeshes != meshes) {
            vanillaShader = stockCutout(path -> client.getResourceManager().getResource(new Identifier("minecraft", path))
                    .map(resource -> resource.getPack() == client.getDefaultResourcePack()).orElse(false));
            checkedMeshes = meshes;
        }
        return vanillaShader;
    }

    private final Matrix4f headPose = new Matrix4f();
    private final Matrix4f partPose = new Matrix4f();
    private final Matrix4f renderMatrix = new Matrix4f();
    private final Vector3f localVertex = new Vector3f();
    private final Vector3f localNormal = new Vector3f();
    private final Matrix3f headNormal=new Matrix3f(),partNormal=new Matrix3f();
    public GlauxBlockEntityRenderer(BlockEntityRendererFactory.Context context) { }
    @Override public void render(GlauxBlockEntity entity,float tickDelta,MatrixStack matrices,VertexConsumerProvider buffers,int light,int overlay){
        GlauxHeadMeshes meshes=GlauxHeadMeshes.current;GlauxRig rig=GlauxRig.current;if(meshes==null||rig==null||entity.getWorld()==null||!GlauxVisuals.inFrustum(entity.renderBounds()))return;
        MinecraftClient client=MinecraftClient.getInstance();double distance=entity.getPos().toCenterPos().squaredDistanceTo(client.gameRenderer.getCamera().getPos());
        GlauxVisuals.Pose pose=distance<400?GlauxVisuals.pose(entity.getPos()):null;double time=entity.getWorld().getTime()+tickDelta;
        float yaw=pose==null||GlauxVisuals.reducedMotion()?0:pose.yaw(tickDelta),pitch=pose==null||GlauxVisuals.reducedMotion()?0:pose.pitch(tickDelta,time),roll=pose==null||GlauxVisuals.reducedMotion()?0:pose.roll(time);
        float facing=(float)Math.toRadians(GlauxBlock.rotationDegrees(entity.getCachedState().get(GlauxBlock.FACING)));
        Vector3f pivot=rig.pivot;
        headPose.translation(.5F, 0, .5F).rotateY(facing).translate(pivot).rotateY(yaw).rotateX(pitch).rotateZ(roll);
        headNormal.set(matrices.peek().getNormalMatrix()).rotateY(facing).rotateY(yaw).rotateX(pitch).rotateZ(roll);
        boolean triangles = meshes.paddedTriangles() && Layers.TRIANGLES != null && IrisHead.colorPass(vanillaShader(client, meshes));
        VertexConsumer consumer = buffers.getBuffer(triangles ? Layers.TRIANGLES : Layers.QUADS);
        // A breaking overlay joins this consumer to a second buffer that requires quads.
        if (triangles && !IrisHead.direct(consumer)) {
            triangles = false;
            consumer = buffers.getBuffer(Layers.QUADS);
        }
        try (DecorSurfaceLighting lighting = DecorSurfaceLighting.acquire(entity.getWorld(), entity.getPos())) {
            int uniformLight = lighting.uniformLight(HEAD_LIGHT_BOUNDS);
            int fixedLight = uniformLight < 0 ? light : DecorSurfaceLighting.withLocalBlockLight(light, uniformLight);
            for (GlauxHeadMeshes.Part part : meshes.atDistance(distance)) {
                partPose.set(headPose);
                partNormal.set(headNormal);
                int index = part.hingeIndex();
                if (index >= 0 && index < rig.hinges.length && distance < 400) {
                    GlauxRig.Hinge hinge = rig.hinges[index];
                    float angle = rig.featherAngle(index, yaw);
                    Vector3f root = hinge.root();
                    Vector3f axis = hinge.axis();
                    partPose.translate(root).rotate(angle, axis).translate(-root.x, -root.y, -root.z);
                    partNormal.rotate(angle, axis);
                }
                renderMatrix.set(matrices.peek().getPositionMatrix()).mul(partPose);
                emit(consumer, part.vertices(), uniformLight < 0 ? lighting : null, fixedLight,
                        meshes.paddedTriangles(), triangles);
            }
        }
    }
    void emit(VertexConsumer out, float[] data, DecorSurfaceLighting lighting, int nativeLight,
              boolean padded, boolean triangles) {
        int light = nativeLight;
        for (int i = 0; i < data.length; i += 8) {
            float x = data[i], y = data[i + 1], z = data[i + 2];
            float nx = data[i + 3], ny = data[i + 4], nz = data[i + 5];
            if (lighting != null) {
                partPose.transformPosition(x, y, z, localVertex);
                partPose.transformDirection(nx, ny, nz, localNormal);
                light = DecorSurfaceLighting.withLocalBlockLight(nativeLight, lighting.surfaceLightAt(
                        localVertex.x, localVertex.y, localVertex.z, localNormal.x, localNormal.y, localNormal.z));
            }
            float px = renderMatrix.m00() * x + renderMatrix.m10() * y + renderMatrix.m20() * z + renderMatrix.m30();
            float py = renderMatrix.m01() * x + renderMatrix.m11() * y + renderMatrix.m21() * z + renderMatrix.m31();
            float pz = renderMatrix.m02() * x + renderMatrix.m12() * y + renderMatrix.m22() * z + renderMatrix.m32();
            float a = partNormal.m00() * nx + partNormal.m10() * ny + partNormal.m20() * nz;
            float b = partNormal.m01() * nx + partNormal.m11() * ny + partNormal.m21() * nz;
            float c = partNormal.m02() * nx + partNormal.m12() * ny + partNormal.m22() * nz;
            float u = data[i + 6], v = data[i + 7];
            out.vertex(px, py, pz, 1f, 1f, 1f, 1f, u, v, OverlayTexture.DEFAULT_UV, light, a, b, c);
            // The baked cache verified that all eight attributes of corners 3 and 4 match.
            // Quad consumers still need both, including during the breaking overlay.
            if (padded && (i & 31) == 16) {
                if (!triangles) out.vertex(px, py, pz, 1f, 1f, 1f, 1f, u, v, OverlayTexture.DEFAULT_UV, light, a, b, c);
                i += 8;
            }
        }
    }
    @Override public boolean rendersOutsideBoundingBox(GlauxBlockEntity entity){return true;}
    @Override public int getRenderDistance(){return 512;}
}
