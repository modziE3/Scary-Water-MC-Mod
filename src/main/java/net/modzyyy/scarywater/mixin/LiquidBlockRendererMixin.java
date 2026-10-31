package net.modzyyy.scarywater.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.modzyyy.scarywater.WaterSurfaceOpacity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * After vanilla has drawn a water block, draws it again (at the same position)
 * a number of times that depends on how deep the water is. See
 * {@link WaterSurfaceOpacity} for why this makes deep water more opaque.
 *
 * Client only. Sodium replaces this renderer, so this does nothing there.
 */
@Mixin(LiquidBlockRenderer.class)
public class LiquidBlockRendererMixin {

    // Chunks are meshed on several threads at once, so the guard is per thread.
    private static final ThreadLocal<Boolean> SCARYWATER_STACKING =
            new ThreadLocal<>();

    @Inject(
            method = "tesselate",
            at = @At("TAIL")
    )
    private void scarywater$stackSurfaceLayers(
            BlockAndTintGetter level,
            BlockPos pos,
            VertexConsumer buffer,
            BlockState blockState,
            FluidState fluidState,
            CallbackInfo ci
    ) {
        // The extra passes call tesselate again; don't stack on top of those.
        if (Boolean.TRUE.equals(SCARYWATER_STACKING.get())) {
            return;
        }

        float layers =
                WaterSurfaceOpacity.extraLayers(level, pos, fluidState);

        if (layers < 0.02F) {
            return;
        }

        LiquidBlockRenderer self = (LiquidBlockRenderer) (Object) this;

        SCARYWATER_STACKING.set(Boolean.TRUE);

        try {
            int whole = (int) layers;

            for (int i = 0; i < whole; i++) {
                self.tesselate(level, pos, buffer, blockState, fluidState);
            }

            float partial = layers - whole;

            if (partial >= 0.02F) {
                self.tesselate(
                        level,
                        pos,
                        new WaterSurfaceOpacity.AlphaScaledConsumer(buffer, partial),
                        blockState,
                        fluidState
                );
            }

        } finally {
            SCARYWATER_STACKING.set(Boolean.FALSE);
        }
    }
}
