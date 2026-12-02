package net.modzyyy.scarywater.compat.sodium;

import net.modzyyy.scarywater.client.rendering.water.SodiumWaterFog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer", remap = false)
public abstract class SodiumChunkRendererMixin {
    @Inject(method = "begin", at = @At("TAIL"), remap = false)
    private void scarywater$applyWaterFog(CallbackInfo ci) {
        SodiumWaterFog.applyToCurrentProgram();
    }
}
