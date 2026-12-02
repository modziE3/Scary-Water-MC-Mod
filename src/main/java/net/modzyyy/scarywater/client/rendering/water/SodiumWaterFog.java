package net.modzyyy.scarywater.client.rendering.water;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.resources.ResourceLocation;
import net.modzyyy.scarywater.ScaryWater;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class SodiumWaterFog {
    private static final String SODIUM_NAMESPACE = "sodium";
    private static final String TERRAIN_SHADER = "blocks/block_layer_opaque";

    private static final int SCENE_DEPTH_UNIT = 4;
    private static final int SCENE_COLOR_UNIT = 5;
    private static final int SHORE_FIELD_UNIT = 6;
    private static final int BLOCK_GRID_UNIT = 7;

    private SodiumWaterFog() {
    }

    @Nullable
    public static String replacementSource(ResourceLocation name) {
        if (!SODIUM_NAMESPACE.equals(name.getNamespace())) {
            return null;
        }

        String path = name.getPath();

        if (!path.equals(TERRAIN_SHADER + ".vsh") && !path.equals(TERRAIN_SHADER + ".fsh")) {
            return null;
        }

        String resource = "assets/" + ScaryWater.MODID + "/shaders/sodium/" + path.substring("blocks/".length());

        try (InputStream stream = SodiumWaterFog.class.getClassLoader().getResourceAsStream(resource)) {
            if (stream == null) {
                ScaryWater.LOGGER.error("[Scary Water] Missing Sodium water shader {}", resource);
                return null;
            }

            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            ScaryWater.LOGGER.error("[Scary Water] Could not read Sodium water shader {}", resource, exception);
            return null;
        }
    }

    public static void applyToCurrentProgram() {
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);

        if (program == 0) {
            return;
        }

        int modeLocation = GL20.glGetUniformLocation(program, "u_SWParams");

        if (WaterFogRenderer.isTracing()) {
            WaterFogRenderer.trace("sodium-pass[" + (WaterFogRenderer.isActive() ? "active" : "inactive")
                    + (modeLocation < 0 ? " NO-SCARYWATER-UNIFORMS" : "")
                    + " " + WaterFogRenderer.describeDrawState() + "]");
        }

        if (WaterFogRenderer.isActive()) {
            WaterFogRenderer.ensureWaterTarget();
        }

        if (modeLocation < 0) {
            if (WaterFogRenderer.isActive()) {
                WaterFogRenderer.markSodiumShaderMissingUniforms();
            }
            return;
        }

        if (!WaterFogRenderer.isActive()) {
            GL20.glUniform4f(modeLocation, 0.0F, 0.0F, 0.0F, 0.0F);
            return;
        }

        GL20.glUniform4f(
                modeLocation,
                WaterFogRenderer.density,
                WaterFogRenderer.shallowTint,
                WaterFogRenderer.saturation,
                WaterFogRenderer.mode
        );

        WaterFogRenderer.markDrawnWithSodiumShader();

        setFloat(program, "u_SWTextureOpacity", WaterFogRenderer.textureOpacity);
        setFloat(program, "u_SWDebug", WaterFogRenderer.debug);
        setVec4(program, "u_SWFoamParams", WaterFogRenderer.foamParams);
        setVec4(program, "u_SWShoreParams", WaterFogRenderer.shoreParams);
        setVec4(program, "u_SWGridParams", WaterFogRenderer.gridParams);
        setFloat(program, "u_SWTime", WaterFogRenderer.waveTime);
        setVec3(program, "u_SWCameraMod", WaterFogRenderer.cameraWrapped);
        setFloat(program, "u_SWDepthZeroToOne", WaterFogRenderer.depthZeroToOne);
        setVec3(program, "u_SWShallowColour", WaterFogRenderer.shallowColour);
        setVec3(program, "u_SWDeepColour", WaterFogRenderer.deepColour);
        setVec4(program, "u_SWWaterStillUV", WaterFogRenderer.stillUV);
        setVec4(program, "u_SWWaterFlowUV", WaterFogRenderer.flowUV);
        setVec4(program, "u_SWWaterOverlayUV", WaterFogRenderer.overlayUV);

        bindTexture(program, "u_SWSceneDepth", SCENE_DEPTH_UNIT, WaterFogRenderer.sceneDepthTexture());
        bindTexture(program, "u_SWSceneColor", SCENE_COLOR_UNIT, WaterFogRenderer.sceneColorTexture());
        bindTexture(program, "u_SWShoreField", SHORE_FIELD_UNIT, ShoreDistanceField.texture());
        bindTexture(program, "u_SWGrid", BLOCK_GRID_UNIT, WaterBlockGrid.texture());
    }

    private static void bindTexture(int program, String name, int unit, int texture) {
        int location = GL20.glGetUniformLocation(program, name);

        if (location < 0) {
            return;
        }

        int previousUnit = GlStateManager._getActiveTexture();
        GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
        GlStateManager._bindTexture(texture);
        GlStateManager._activeTexture(previousUnit);

        GL20.glUniform1i(location, unit);
    }

    private static void setFloat(int program, String name, float value) {
        int location = GL20.glGetUniformLocation(program, name);

        if (location >= 0) {
            GL20.glUniform1f(location, value);
        }
    }

    private static void setVec3(int program, String name, float[] value) {
        int location = GL20.glGetUniformLocation(program, name);

        if (location >= 0) {
            GL20.glUniform3f(location, value[0], value[1], value[2]);
        }
    }

    private static void setVec4(int program, String name, float[] value) {
        int location = GL20.glGetUniformLocation(program, name);

        if (location >= 0) {
            GL20.glUniform4f(location, value[0], value[1], value[2], value[3]);
        }
    }
}
