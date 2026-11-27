package com.oliver.daedalon.mixin.client;

import com.oliver.daedalon.client.DaedalonPropertyPickGesture;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
abstract class PropertyPickMouseMixin {
    @Inject(method = {"onMouseButton", "onMouseScroll"}, at = @At("HEAD"))
    private void daedalon$cancelMouseChord(CallbackInfo ci) {
        DaedalonPropertyPickGesture.cancel();
    }
}
