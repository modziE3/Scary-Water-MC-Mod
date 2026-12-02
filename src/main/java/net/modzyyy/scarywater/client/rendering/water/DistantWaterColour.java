package net.modzyyy.scarywater.client.rendering.water;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.modzyyy.scarywater.ClientConfig;
import net.modzyyy.scarywater.ScaryWater;

import java.io.InputStream;
import java.util.Optional;

public final class DistantWaterColour {
    private static final ResourceLocation WATER_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/block/water_still.png");

    private static volatile float meanBrightness = 0.694F;
    private static volatile float meanAlpha = 0.7F;
    private static volatile float meanPremultiplied = 0.694F * 0.7F;
    private static boolean measured = false;

    private DistantWaterColour() {
    }

    public static int get(int biomeTint) {
        if (!ClientConfig.SPEC.isLoaded() || !ClientConfig.SURFACE_FOG_ENABLED.getAsBoolean()) {
            return -1;
        }

        int deep = ClientConfig.parseHexColor(
                ClientConfig.DEEP_WATER_COLOR.get(),
                ClientConfig.DEFAULT_DEEP_WATER_COLOR
        );

        float opacity = ClientConfig.WATER_TEXTURE_OPACITY.get().floatValue();
        float saturation = ClientConfig.WATER_TEXTURE_SATURATION.get().floatValue();

        float tintR = ((biomeTint >> 16) & 0xFF) / 255.0F;
        float tintG = ((biomeTint >> 8) & 0xFF) / 255.0F;
        float tintB = (biomeTint & 0xFF) / 255.0F;
        float luma = 0.2126F * tintR + 0.7152F * tintG + 0.0722F * tintB;
        tintR = luma + (tintR - luma) * saturation;
        tintG = luma + (tintG - luma) * saturation;
        tintB = luma + (tintB - luma) * saturation;

        float deepWeight = 1.0F - opacity * meanAlpha;
        float textureWeight = opacity * meanPremultiplied;
        float brightness = Math.max(meanBrightness, 0.05F);

        int r = toChannel((((deep >> 16) & 0xFF) / 255.0F * deepWeight + textureWeight * tintR) / brightness);
        int g = toChannel((((deep >> 8) & 0xFF) / 255.0F * deepWeight + textureWeight * tintG) / brightness);
        int b = toChannel(((deep & 0xFF) / 255.0F * deepWeight + textureWeight * tintB) / brightness);

        return r << 16 | g << 8 | b;
    }

    private static int toChannel(float value) {
        return Math.max(0, Math.min(255, Math.round(value * 255.0F)));
    }

    static void measureTextureIfNeeded(Minecraft minecraft) {
        if (measured) {
            return;
        }

        measured = true;

        try {
            Optional<Resource> resource = minecraft.getResourceManager().getResource(WATER_TEXTURE);

            if (resource.isEmpty()) {
                return;
            }

            try (InputStream stream = resource.get().open(); NativeImage image = NativeImage.read(stream)) {
                int size = Math.min(image.getWidth(), image.getHeight());
                double brightness = 0.0;
                double alpha = 0.0;
                double premultiplied = 0.0;

                for (int y = 0; y < size; y++) {
                    for (int x = 0; x < size; x++) {
                        int abgr = image.getPixelRGBA(x, y);
                        double a = ((abgr >>> 24) & 0xFF) / 255.0;
                        double rgb = ((abgr & 0xFF) + ((abgr >> 8) & 0xFF) + ((abgr >> 16) & 0xFF)) / (3.0 * 255.0);
                        brightness += rgb;
                        alpha += a;
                        premultiplied += rgb * a;
                    }
                }

                double count = (double) size * size;
                meanBrightness = (float) (brightness / count);
                meanAlpha = (float) (alpha / count);
                meanPremultiplied = (float) (premultiplied / count);

                ScaryWater.LOGGER.info("[Scary Water] Water texture measured: brightness {}, alpha {}",
                        meanBrightness, meanAlpha);
            }
        } catch (Exception exception) {
            ScaryWater.LOGGER.warn("[Scary Water] Could not measure the water texture; using default values.",
                    exception);
        }
    }
}
