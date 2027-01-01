package dev.util.mixin;

import dev.util.Jarvis;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class ZoomMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void jarvis$zoom(CallbackInfoReturnable<Float> cir) {
        if (Jarvis.zoom) cir.setReturnValue(cir.getReturnValue() / 4);
    }
}
