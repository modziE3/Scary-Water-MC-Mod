package net.modzyyy.scarywater.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.modzyyy.scarywater.ServerSettings;
import net.modzyyy.scarywater.WaterSurface;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.extensions.ILivingEntityExtension;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ILivingEntityExtension.class)
public interface LivingEntityMixin {
    @Inject(
            method = "jumpInFluid",
            at = @At("HEAD"),
            cancellable = true
    )
    private void scarywater$limitWaterHeight(
            FluidType type,
            CallbackInfo ci
    ) {
        LivingEntity entity = ((ILivingEntityExtension) (Object) this).self();

        if (!(entity instanceof Player player)) {
            return;
        }

        if (type != NeoForgeMod.WATER_TYPE.value()) {
            return;
        }

        boolean clientSide = player.level().isClientSide();

        if (!ServerSettings.treadingEnabled(clientSide)) {
            return;
        }

        if (WaterSurface.isTooHighWhileTreading(player, ServerSettings.allowedEyeHeight(clientSide))) {
            ci.cancel();
        }
    }
}
