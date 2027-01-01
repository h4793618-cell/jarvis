package dev.util.mixin;

import dev.util.Cam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean thirdPerson;
    @Shadow protected abstract void setPos(Vec3d pos);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void jarvis$move(CallbackInfo ci) {
        var client = MinecraftClient.getInstance();
        if (!Cam.active() || client.player == null) return;
        float delta = client.getRenderTickCounter().getTickProgress(false);
        thirdPerson = true;
        setRotation(Cam.yaw, Cam.pitch);
        if (Cam.freecam) {
            setPos(Cam.lastPos.lerp(Cam.pos, delta));
        } else {
            Vec3d back = Vec3d.fromPolar(Cam.pitch, Cam.yaw).multiply(-4);
            setPos(client.player.getCameraPosVec(delta).add(back));
        }
    }
}
