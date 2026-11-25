package net.modzyyy.scarywater.client.rendering.water;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.modzyyy.scarywater.ScaryWater;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;

@EventBusSubscriber(
        modid = ScaryWater.MODID,
        value = Dist.CLIENT
)
public final class WaterFogShader {
    private static final ResourceLocation LOCATION =
            ResourceLocation.fromNamespaceAndPath(
                    ScaryWater.MODID,
                    "rendertype_water_fog"
            );

    @Nullable
    private static ShaderInstance shader;

    private WaterFogShader() {
    }

    @Nullable
    public static ShaderInstance get() {
        return shader;
    }

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(
                new ShaderInstance(
                        event.getResourceProvider(),
                        LOCATION,
                        DefaultVertexFormat.BLOCK
                ),
                loaded -> shader = loaded
        );
    }
}
