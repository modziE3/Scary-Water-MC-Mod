package net.modzyyy.scarywater.client.rendering.water;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.Uniform;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.FogType;
import net.modzyyy.scarywater.ClientConfig;
import net.modzyyy.scarywater.ScaryWater;
import net.modzyyy.scarywater.ShaderCompat;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

@EventBusSubscriber(
        modid = ScaryWater.MODID,
        value = Dist.CLIENT
)
public final class WaterFogRenderer {
    private static final ResourceLocation WATER_STILL =
            ResourceLocation.withDefaultNamespace("block/water_still");

    private static final ResourceLocation WATER_FLOW =
            ResourceLocation.withDefaultNamespace("block/water_flow");

    private static final float NEAR_PLANE = 0.05F;

    @Nullable
    private static TextureTarget sceneCopy;

    private static boolean active = false;
    private static boolean failed = false;

    private WaterFogRenderer() {
    }

        public static boolean isActive() {
        return active;
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();

        if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            active = prepare(event.getCamera());
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                || stage == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            active = false;
        }
    }

    private static boolean prepare(Camera camera) {
        if (failed || !shouldApply()) {
            return false;
        }

        ShaderInstance shader = WaterFogShader.get();

        if (shader == null) {
            return false;
        }

        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget main = minecraft.getMainRenderTarget();

        try {
            copyScene(main);
        } catch (RuntimeException exception) {
            failed = true;
            ScaryWater.LOGGER.error(
                    "[Scary Water] Could not copy the scene; surface water fog disabled.",
                    exception
            );
            return false;
        }

        shader.setSampler("SceneDepthSampler", sceneCopy.getDepthTextureId());
        shader.setSampler("SceneColorSampler", sceneCopy.getColorTextureId());

        setUniform(shader, "DepthRange", NEAR_PLANE, minecraft.gameRenderer.getDepthFar());

        var blockAtlas = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        setSpriteUniform(shader, "WaterStillUV", blockAtlas.apply(WATER_STILL));
        setSpriteUniform(shader, "WaterFlowUV", blockAtlas.apply(WATER_FLOW));

        Uniform params = shader.getUniform("SurfaceFogParams");

        if (params != null) {
            params.set(
                    ClientConfig.SURFACE_FOG_DENSITY.get().floatValue(),
                    ClientConfig.SHALLOW_TINT.get().floatValue(),
                    ClientConfig.WATER_TEXTURE_SATURATION.get().floatValue(),
                    camera.getFluidInCamera() == FogType.WATER ? 2.0F : 1.0F
            );
        }

        Uniform textureOpacity = shader.getUniform("TextureOpacity");

        if (textureOpacity != null) {
            textureOpacity.set(ClientConfig.WATER_TEXTURE_OPACITY.get().floatValue());
        }

        setColourUniform(shader, "ShallowColour", ClientConfig.SHALLOW_WATER_COLOR.get(), ClientConfig.DEFAULT_SHALLOW_WATER_COLOR);
        setColourUniform(shader, "DeepColour", ClientConfig.DEEP_WATER_COLOR.get(), ClientConfig.DEFAULT_DEEP_WATER_COLOR);

        return true;
    }

    private static void setColourUniform(ShaderInstance shader, String name, String hex, int fallback) {
        Uniform uniform = shader.getUniform(name);

        if (uniform == null) {
            return;
        }

        int rgb = ClientConfig.parseHexColor(hex, fallback);

        uniform.set(
                ((rgb >> 16) & 0xFF) / 255.0F,
                ((rgb >> 8) & 0xFF) / 255.0F,
                (rgb & 0xFF) / 255.0F
        );
    }

    private static boolean shouldApply() {
        if (!ClientConfig.SPEC.isLoaded()
                || !ClientConfig.SURFACE_FOG_ENABLED.getAsBoolean()) {
            return false;
        }

        return ClientConfig.APPLY_WITH_SHADER_PACKS.getAsBoolean()
                || !ShaderCompat.isShaderPackActive();
    }

    private static void copyScene(RenderTarget main) {
        if (sceneCopy == null) {
            sceneCopy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        } else if (sceneCopy.width != main.width || sceneCopy.height != main.height) {
            sceneCopy.resize(main.width, main.height, Minecraft.ON_OSX);
        }

        if (main.isStencilEnabled() && !sceneCopy.isStencilEnabled()) {
            sceneCopy.enableStencil();
        }

        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);

        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sceneCopy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(
                0, 0, main.width, main.height,
                0, 0, sceneCopy.width, sceneCopy.height,
                GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT,
                GL11.GL_NEAREST
        );

        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
    }

    private static void setUniform(ShaderInstance shader, String name, float x, float y) {
        Uniform uniform = shader.getUniform(name);

        if (uniform != null) {
            uniform.set(x, y);
        }
    }

    private static void setSpriteUniform(ShaderInstance shader, String name, TextureAtlasSprite sprite) {
        Uniform uniform = shader.getUniform(name);

        if (uniform != null) {
            uniform.set(sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1());
        }
    }
}
