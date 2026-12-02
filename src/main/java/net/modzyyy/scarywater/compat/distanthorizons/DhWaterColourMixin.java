package net.modzyyy.scarywater.compat.distanthorizons;

import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.biome.Biome;
import net.modzyyy.scarywater.client.rendering.water.DistantWaterColour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.common.wrappers.block.AbstractDhTintGetter_neoforge", remap = false)
public abstract class DhWaterColourMixin {
    @Redirect(
            method = "tryGetClientBiomeColor",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/ColorResolver;getColor(Lnet/minecraft/world/level/biome/Biome;DD)I"
            ),
            remap = false
    )
    private int scarywater$distantWaterColour(ColorResolver resolver, Biome biome, double x, double z) {
        int biomeColour = resolver.getColor(biome, x, z);

        if (resolver == BiomeColors.WATER_COLOR_RESOLVER) {
            int colour = DistantWaterColour.get(biomeColour);

            if (colour >= 0) {
                return colour;
            }
        }

        return biomeColour;
    }
}
