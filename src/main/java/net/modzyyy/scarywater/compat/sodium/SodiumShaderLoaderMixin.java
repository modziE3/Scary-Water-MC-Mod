package net.modzyyy.scarywater.compat.sodium;

import net.minecraft.resources.ResourceLocation;
import net.modzyyy.scarywater.client.rendering.water.SodiumWaterFog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader", remap = false)
public abstract class SodiumShaderLoaderMixin {
    @Inject(method = "getShaderSource", at = @At("HEAD"), cancellable = true, remap = false)
    private static void scarywater$useWaterShader(ResourceLocation name, CallbackInfoReturnable<String> cir) {
        String replacement = SodiumWaterFog.replacementSource(name);

        if (replacement != null) {
            cir.setReturnValue(replacement);
        }
    }
}
