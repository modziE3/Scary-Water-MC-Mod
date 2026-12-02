package net.modzyyy.scarywater.mixin;

import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import net.modzyyy.scarywater.ServerSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Boat.class)
public abstract class BoatMixin {
    @Shadow
    private Boat.Status status;

    @Unique
    private Vec3 scarywater$velocityBeforePush = Vec3.ZERO;

    @Inject(method = "controlBoat", at = @At("HEAD"))
    private void scarywater$rememberVelocity(CallbackInfo ci) {
        scarywater$velocityBeforePush = ((Boat) (Object) this).getDeltaMovement();
    }

    @Inject(method = "controlBoat", at = @At("TAIL"))
    private void scarywater$scalePush(CallbackInfo ci) {
        Boat boat = (Boat) (Object) this;
        boolean clientSide = boat.level().isClientSide();
        boolean onLand = status == Boat.Status.ON_LAND;
        double speed = onLand ? ServerSettings.boatLandSpeed(clientSide) : ServerSettings.boatWaterSpeed(clientSide);

        if (speed == 1.0) {
            return;
        }

        Vec3 after = boat.getDeltaMovement();
        Vec3 push = after.subtract(scarywater$velocityBeforePush);
        boat.setDeltaMovement(scarywater$velocityBeforePush.add(push.scale(speed)));
    }
}
