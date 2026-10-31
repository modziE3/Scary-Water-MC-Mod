package net.modzyyy.scarywater;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;

/**
 * Water surface opacity is baked into chunk meshes, so changing its settings
 * needs a chunk rebuild to take effect. Doing it automatically saves the
 * player a trip through F3 + A.
 */
@EventBusSubscriber(
        modid = ScaryWater.MODID,
        value = Dist.CLIENT
)
public class ClientConfigEvents {

    private static String lastMeshSettings = null;

    @SubscribeEvent
    public static void onConfigReload(ModConfigEvent.Reloading event) {

        if (event.getConfig().getSpec() != ClientConfig.SPEC) {
            return;
        }

        String settings =
                ClientConfig.SURFACE_OPACITY_ENABLED.get() + "|"
                        + ClientConfig.SURFACE_OPACITY_START_DEPTH.get() + "|"
                        + ClientConfig.SURFACE_OPAQUE_DEPTH.get() + "|"
                        + ClientConfig.SURFACE_EXTRA_LAYERS.get() + "|"
                        + ClientConfig.APPLY_WITH_SHADER_PACKS.get();

        if (settings.equals(lastMeshSettings)) {
            return;
        }

        boolean firstLoad = lastMeshSettings == null;
        lastMeshSettings = settings;

        if (firstLoad) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();

        // Config events may arrive off the main thread.
        minecraft.execute(() -> {
            if (minecraft.level != null) {
                minecraft.levelRenderer.allChanged();
            }
        });
    }
}
