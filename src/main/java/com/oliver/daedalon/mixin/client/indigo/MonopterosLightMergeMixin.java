package com.oliver.daedalon.mixin.client.indigo;

import com.oliver.daedalon.client.model.obj.MonopterosSurfaceLighting;
import net.fabricmc.fabric.impl.client.indigo.renderer.mesh.MutableQuadViewImpl;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.AbstractBlockRenderContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Indigo's owner-cell light floor must not overwrite the dome's per-side block light. */
@Mixin(value = AbstractBlockRenderContext.class, remap = false)
abstract class MonopterosLightMergeMixin {
    @Inject(method = "shadeQuad", at = @At("HEAD"))
    private void daedalon$saveDomeLight(MutableQuadViewImpl quad, boolean vanilla, boolean ao, boolean emissive,
                                       CallbackInfo ci) {
        MonopterosSurfaceLighting.saveBlockChannel(quad);
    }

    @Inject(method = "shadeQuad", at = @At("RETURN"))
    private void daedalon$restoreDomeLight(MutableQuadViewImpl quad, boolean vanilla, boolean ao, boolean emissive,
                                          CallbackInfo ci) {
        MonopterosSurfaceLighting.restoreBlockChannel(quad);
    }
}
