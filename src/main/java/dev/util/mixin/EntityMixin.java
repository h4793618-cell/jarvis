package dev.util.mixin;

import dev.util.Cam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void jarvis$look(double dx, double dy, CallbackInfo ci) {
        if (!Cam.active() || (Object) this != MinecraftClient.getInstance().player) return;
        Cam.yaw += (float) dx * 0.15f;
        Cam.pitch = MathHelper.clamp(Cam.pitch + (float) dy * 0.15f, -90, 90);
        ci.cancel();
    }
}
