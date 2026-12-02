package net.modzyyy.scarywater.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.modzyyy.scarywater.client.rendering.water.WaterSurfaceClip;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At("TAIL"))
    private void scarywater$keepNearPlaneOffWaterSurface(
            BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse, float partialTick,
            CallbackInfo ci
    ) {
        Camera camera = (Camera) (Object) this;
        Vec3 position = camera.getPosition();
        double y = WaterSurfaceClip.adjustedY(camera, level);

        if (y != position.y) {
            setPosition(position.x, y, position.z);
        }
    }
}
