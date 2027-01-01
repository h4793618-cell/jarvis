package dev.util.mixin;

import dev.util.Jarvis;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public class LedgeMixin {
    @Inject(method = "clipAtLedge", at = @At("HEAD"), cancellable = true)
    private void jarvis$safeWalk(CallbackInfoReturnable<Boolean> cir) {
        if (Jarvis.safeWalk && (Object) this == MinecraftClient.getInstance().player) {
            cir.setReturnValue(true);
        }
    }
}
