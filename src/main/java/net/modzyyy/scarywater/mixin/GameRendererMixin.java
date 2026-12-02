package net.modzyyy.scarywater.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.modzyyy.scarywater.client.rendering.water.WaterFogRenderer;
import net.modzyyy.scarywater.client.rendering.water.WaterFogShader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(
            method = "getRendertypeTranslucentShader",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void scarywater$useWaterFogShader(CallbackInfoReturnable<ShaderInstance> cir) {
        if (!WaterFogRenderer.isActive()) {
            return;
        }

        ShaderInstance shader = WaterFogShader.get();

        if (shader != null) {
            WaterFogRenderer.markDrawnWithVanillaShader();
            cir.setReturnValue(shader);
        }
    }
}
