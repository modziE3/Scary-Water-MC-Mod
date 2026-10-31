package net.modzyyy.scarywater;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;

/**
 * Decides how many extra translucent layers to stack on a surface water block.
 *
 * Vanilla water gets its see-through look from the texture's alpha, and vertex
 * alpha is multiplied with it, so it can only make water MORE transparent.
 * To make deep water more opaque, the same water faces are drawn again at
 * exactly the same position: translucent blending compounds, so two layers
 * of 65% opaque water read as roughly 88% opaque, three as roughly 96%.
 *
 * The last layer is drawn with a fractional alpha so opacity changes smoothly
 * with depth instead of in visible steps.
 */
public final class WaterSurfaceOpacity {

    private WaterSurfaceOpacity() {
    }

    /**
     * @return the number of extra layers to draw for this water block, as a
     *         fraction (e.g. 1.4 = one full layer plus a 40% one). 0 = none.
     */
    public static float extraLayers(
            BlockAndTintGetter level,
            BlockPos pos,
            FluidState fluidState
    ) {
        // This runs on chunk meshing threads; a failure here must never kill the mesh job.
        try {

            if (!ClientConfig.SURFACE_OPACITY_ENABLED.getAsBoolean()
                    || !ClientConfig.shaderPackAllowsEffects()) {
                return 0.0F;
            }

            int maxLayers = ClientConfig.SURFACE_EXTRA_LAYERS.get();

            if (maxLayers <= 0 || !fluidState.is(FluidTags.WATER)) {
                return 0.0F;
            }

            // Only the top block of a column has an exposed surface.
            if (level.getFluidState(pos.above()).is(FluidTags.WATER)) {
                return 0.0F;
            }

            double start = ClientConfig.SURFACE_OPACITY_START_DEPTH.get();
            double full = Math.max(
                    ClientConfig.SURFACE_OPAQUE_DEPTH.get(),
                    start + 1.0
            );

            int cap = (int) Math.ceil(full);
            int depth = 0;

            BlockPos.MutableBlockPos cursor = pos.mutable();

            while (depth < cap
                    && level.getFluidState(cursor).is(FluidTags.WATER)) {
                depth++;
                cursor.move(Direction.DOWN);
            }

            double t = Mth.clamp((depth - start) / (full - start), 0.0, 1.0);

            return (float) (t * maxLayers);

        } catch (RuntimeException e) {
            return 0.0F;
        }
    }

    /**
     * Passes vertices through to the real buffer with their alpha scaled down.
     */
    public static final class AlphaScaledConsumer extends VertexConsumerWrapper {

        private final float scale;

        public AlphaScaledConsumer(VertexConsumer parent, float scale) {
            super(parent);
            this.scale = scale;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            parent.setColor(r, g, b, Math.round(a * scale));
            return this;
        }
    }
}
