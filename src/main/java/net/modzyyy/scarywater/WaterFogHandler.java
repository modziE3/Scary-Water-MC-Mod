package net.modzyyy.scarywater;

import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Replaces vanilla's long, bright underwater fog with a short, darkening one.
 *
 * Two effects:
 *  - Fog distance: terrain (and anything else) beyond the configured visibility is
 *    fully fog-coloured, so the sky at the horizon and the shape of distant
 *    seabed can no longer be seen.
 *  - Fog colour: darkens with depth, using sky light at the camera as the depth proxy.
 */
@EventBusSubscriber(
        modid = ScaryWater.MODID,
        value = Dist.CLIENT
)
public class WaterFogHandler {

    // Vanilla uses start = -8 with end = 96. Starting fog behind the camera, as a
    // fraction of the end distance, approximates exponential absorption: fog builds
    // quickly near the camera and levels off towards the end distance.
    private static final float START_FRACTION = -0.35F;

    // Vanilla applies this to biomes tagged HAS_CLOSER_WATER_FOG (swamps, mangroves).
    private static final float MURKY_BIOME_MULTIPLIER = 0.6F;

    // Smoothing so fog colour does not step visibly as sky light changes by one per block.
    private static final float LIGHT_SMOOTHING = 0.05F;

    private static float smoothedSkyLight = 1.0F;
    private static boolean wasUnderwater = false;

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {

        if (!shouldApply()) {
            return;
        }

        Camera camera = event.getCamera();

        if (camera.getFluidInCamera() != FogType.WATER) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;

        if (level == null) {
            return;
        }

        float end = ClientConfig.WATER_VISIBILITY.get().floatValue();

        if (camera.getEntity() instanceof LivingEntity living
                && living.hasEffect(MobEffects.CONDUIT_POWER)) {
            end *= ClientConfig.CONDUIT_VISIBILITY_MULTIPLIER.get().floatValue();
        }

        BlockPos cameraPos = BlockPos.containing(camera.getPosition());

        if (level.getBiome(cameraPos).is(BiomeTags.HAS_CLOSER_WATER_FOG)) {
            end *= MURKY_BIOME_MULTIPLIER;
        }

        // Never push the fog end past the real far plane.
        end = Math.min(end, minecraft.gameRenderer.getRenderDistance());

        event.setNearPlaneDistance(end * START_FRACTION);
        event.setFarPlaneDistance(end);
        event.setFogShape(FogShape.SPHERE);

        // Cancelling tells NeoForge to use the values set above instead of vanilla's.
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {

        Camera camera = event.getCamera();

        boolean underwater =
                shouldApply() && camera.getFluidInCamera() == FogType.WATER;

        if (!underwater) {
            wasUnderwater = false;
            return;
        }

        double darkening = ClientConfig.DEPTH_DARKENING.get();

        if (darkening <= 0.0) {
            return;
        }

        ClientLevel level = Minecraft.getInstance().level;

        if (level == null) {
            return;
        }

        BlockPos cameraPos = BlockPos.containing(camera.getPosition());

        // Water removes one level of sky light per block, and solid cover removes it
        // entirely, so this tracks both depth and being under an overhang.
        float targetSkyLight =
                level.getBrightness(LightLayer.SKY, cameraPos) / 15.0F;

        if (!wasUnderwater) {
            smoothedSkyLight = targetSkyLight;
            wasUnderwater = true;
        } else {
            smoothedSkyLight +=
                    (targetSkyLight - smoothedSkyLight) * LIGHT_SMOOTHING;
        }

        float factor =
                (float) Mth.lerp(darkening, 1.0, smoothedSkyLight);

        event.setRed(event.getRed() * factor);
        event.setGreen(event.getGreen() * factor);
        event.setBlue(event.getBlue() * factor);
    }

    private static boolean shouldApply() {

        if (!ClientConfig.WATER_FOG_ENABLED.getAsBoolean()) {
            return false;
        }

        return ClientConfig.shaderPackAllowsEffects();
    }
}
