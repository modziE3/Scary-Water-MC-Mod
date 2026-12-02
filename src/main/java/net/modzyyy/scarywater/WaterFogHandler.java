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

@EventBusSubscriber(
        modid = ScaryWater.MODID,
        value = Dist.CLIENT
)
public class WaterFogHandler {
    private static final float START_FRACTION = -0.35F;

    private static final float MURKY_BIOME_MULTIPLIER = 0.6F;

    private static final float LIGHT_SMOOTHING = 0.05F;

    private static final float NIGHT_BRIGHTNESS = 0.15F;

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

        end = Math.min(end, minecraft.gameRenderer.getRenderDistance());

        event.setNearPlaneDistance(end * START_FRACTION);
        event.setFarPlaneDistance(end);
        event.setFogShape(FogShape.SPHERE);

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

        ClientLevel level = Minecraft.getInstance().level;

        if (level == null) {
            return;
        }

        int deep = ClientConfig.parseHexColor(
                ClientConfig.DEEP_WATER_COLOR.get(),
                ClientConfig.DEFAULT_DEEP_WATER_COLOR
        );

        float partialTick = (float) event.getPartialTick();
        float daylight = Mth.lerp(level.getSkyDarken(partialTick), NIGHT_BRIGHTNESS, 1.0F);

        float red = ((deep >> 16) & 0xFF) / 255.0F * daylight;
        float green = ((deep >> 8) & 0xFF) / 255.0F * daylight;
        float blue = (deep & 0xFF) / 255.0F * daylight;

        double darkening = ClientConfig.DEPTH_DARKENING.get();

        if (darkening > 0.0) {
            BlockPos cameraPos = BlockPos.containing(camera.getPosition());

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

            red *= factor;
            green *= factor;
            blue *= factor;
        }

        event.setRed(red);
        event.setGreen(green);
        event.setBlue(blue);
    }

    private static boolean shouldApply() {
        if (!ClientConfig.WATER_FOG_ENABLED.getAsBoolean()) {
            return false;
        }

        if (!ClientConfig.APPLY_WITH_SHADER_PACKS.getAsBoolean()
                && ShaderCompat.isShaderPackActive()) {
            return false;
        }

        return true;
    }
}
