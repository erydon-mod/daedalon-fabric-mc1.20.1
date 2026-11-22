package com.oliver.daedalon.client.glaux.model;

import com.oliver.daedalon.client.glaux.GlauxVisuals;
import com.oliver.daedalon.client.model.obj.DecorSurfaceLighting;
import com.oliver.daedalon.glaux.GlauxBlock;
import com.oliver.daedalon.glaux.GlauxBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.screen.PlayerScreenHandler;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Static body is chunk geometry. Only the cached head is emitted each frame. */
public final class GlauxBlockEntityRenderer implements BlockEntityRenderer<GlauxBlockEntity> {
    private static final RenderLayer LAYER=RenderLayer.getEntityCutoutNoCull(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE);
    private final Matrix4f headPose = new Matrix4f();
    private final Matrix4f partPose = new Matrix4f();
    private final Matrix4f renderMatrix = new Matrix4f();
    private final Vector3f localVertex = new Vector3f();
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
        VertexConsumer consumer=buffers.getBuffer(LAYER);
        try (DecorSurfaceLighting lighting = DecorSurfaceLighting.acquire(entity.getWorld(), entity.getPos())) {
            int uniformLight = lighting.uniformLight(GlauxBlockEntity.HEAD_RENDER_BOUNDS);
            int fixedLight = uniformLight < 0 ? light : DecorSurfaceLighting.brighter(light, uniformLight);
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
                emit(consumer, part.vertices(), uniformLight < 0 ? lighting : null, fixedLight);
            }
        }
    }
    private void emit(VertexConsumer out, float[] data, DecorSurfaceLighting lighting, int nativeLight) {
        float previousX = Float.NaN, previousY = Float.NaN, previousZ = Float.NaN;
        int light = nativeLight;
        for (int i = 0; i < data.length; i += 8) {
            float x = data[i], y = data[i + 1], z = data[i + 2];
            float nx = data[i + 3], ny = data[i + 4], nz = data[i + 5];
            // Each OBJ triangle emits its final corner twice. Reuse that light sample.
            if (lighting != null && (x != previousX || y != previousY || z != previousZ)) {
                partPose.transformPosition(x, y, z, localVertex);
                light = DecorSurfaceLighting.brighter(nativeLight, lighting.lightAt(localVertex.x, localVertex.y, localVertex.z));
                previousX = x;
                previousY = y;
                previousZ = z;
            }
            float px = renderMatrix.m00() * x + renderMatrix.m10() * y + renderMatrix.m20() * z + renderMatrix.m30();
            float py = renderMatrix.m01() * x + renderMatrix.m11() * y + renderMatrix.m21() * z + renderMatrix.m31();
            float pz = renderMatrix.m02() * x + renderMatrix.m12() * y + renderMatrix.m22() * z + renderMatrix.m32();
            float a = partNormal.m00() * nx + partNormal.m10() * ny + partNormal.m20() * nz;
            float b = partNormal.m01() * nx + partNormal.m11() * ny + partNormal.m21() * nz;
            float c = partNormal.m02() * nx + partNormal.m12() * ny + partNormal.m22() * nz;
            out.vertex(px, py, pz).color(255, 255, 255, 255)
                    .texture(data[i + 6], data[i + 7]).overlay(OverlayTexture.DEFAULT_UV)
                    .light(light).normal(a, b, c).next();
        }
    }
    @Override public boolean rendersOutsideBoundingBox(GlauxBlockEntity entity){return true;}
    @Override public int getRenderDistance(){return 512;}
}
