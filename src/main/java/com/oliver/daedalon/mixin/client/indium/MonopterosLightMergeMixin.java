package com.oliver.daedalon.mixin.client.indium;

import com.oliver.daedalon.client.model.obj.MonopterosSurfaceLighting;
import link.infra.indium.renderer.mesh.MutableQuadViewImpl;
import link.infra.indium.renderer.render.AbstractBlockRenderContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Indium's owner-cell light floor must not overwrite the dome's per-side block light. */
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
