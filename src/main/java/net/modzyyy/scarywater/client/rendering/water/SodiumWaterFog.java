package net.modzyyy.scarywater.client.rendering.water;

import com.mojang.blaze3d.platform.GlStateManager;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.resources.ResourceLocation;
import net.modzyyy.scarywater.ScaryWater;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

import java.io.IOException;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;

public final class SodiumWaterFog {
    private static final String SODIUM_NAMESPACE = "sodium";
    private static final String TERRAIN_SHADER = "blocks/block_layer_opaque";

    private static final int SCENE_DEPTH_UNIT = 4;
    private static final int SCENE_COLOR_UNIT = 5;
    private static final int SHORE_FIELD_UNIT = 6;
    private static final int BLOCK_GRID_UNIT = 7;

    private static final FloatBuffer invProjBuffer = BufferUtils.createFloatBuffer(16);
    private static final Int2ObjectOpenHashMap<ProgramUniforms> UNIFORM_CACHE = new Int2ObjectOpenHashMap<>();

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

        UNIFORM_CACHE.clear();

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

        ProgramUniforms uniforms = UNIFORM_CACHE.get(program);
        if (uniforms == null) {
            uniforms = new ProgramUniforms(program);
            UNIFORM_CACHE.put(program, uniforms);
        }

        int modeLocation = uniforms.params;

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

        setFloat(uniforms.textureOpacity, WaterFogRenderer.textureOpacity);
        setFloat(uniforms.debug, WaterFogRenderer.debug);
        setVec4(uniforms.foamParams, WaterFogRenderer.foamParams);
        setVec4(uniforms.shoreParams, WaterFogRenderer.shoreParams);
        setVec4(uniforms.gridParams, WaterFogRenderer.gridParams);
        setFloat(uniforms.time, WaterFogRenderer.waveTime);
        setVec3(uniforms.cameraMod, WaterFogRenderer.cameraWrapped);
        setFloat(uniforms.depthZeroToOne, WaterFogRenderer.depthZeroToOne);
        setVec3(uniforms.shallowColour, WaterFogRenderer.shallowColour);
        setVec3(uniforms.deepColour, WaterFogRenderer.deepColour);
        setVec4(uniforms.waterStillUV, WaterFogRenderer.stillUV);
        setVec4(uniforms.waterFlowUV, WaterFogRenderer.flowUV);
        setVec4(uniforms.waterOverlayUV, WaterFogRenderer.overlayUV);

        if (uniforms.invProjMat >= 0) {
            invProjBuffer.clear();
            WaterFogRenderer.invProjMat.get(invProjBuffer);
            GL20.glUniformMatrix4fv(uniforms.invProjMat, false, invProjBuffer);
        }

        bindTexture(uniforms.sceneDepth, SCENE_DEPTH_UNIT, WaterFogRenderer.sceneDepthTexture());
        bindTexture(uniforms.sceneColor, SCENE_COLOR_UNIT, WaterFogRenderer.sceneColorTexture());
        bindTexture(uniforms.shoreField, SHORE_FIELD_UNIT, ShoreDistanceField.texture());
        bindTexture(uniforms.grid, BLOCK_GRID_UNIT, WaterBlockGrid.texture());
    }

    private static void bindTexture(int location, int unit, int texture) {
        if (location < 0) {
            return;
        }

        int previousUnit = GlStateManager._getActiveTexture();
        GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
        GlStateManager._bindTexture(texture);
        GlStateManager._activeTexture(previousUnit);

        GL20.glUniform1i(location, unit);
    }

    private static void setFloat(int location, float value) {
        if (location >= 0) {
            GL20.glUniform1f(location, value);
        }
    }

    private static void setVec3(int location, float[] value) {
        if (location >= 0) {
            GL20.glUniform3f(location, value[0], value[1], value[2]);
        }
    }

    private static void setVec4(int location, float[] value) {
        if (location >= 0) {
            GL20.glUniform4f(location, value[0], value[1], value[2], value[3]);
        }
    }

    private static final class ProgramUniforms {
        final int params;
        final int textureOpacity;
        final int debug;
        final int foamParams;
        final int shoreParams;
        final int gridParams;
        final int time;
        final int cameraMod;
        final int depthZeroToOne;
        final int shallowColour;
        final int deepColour;
        final int waterStillUV;
        final int waterFlowUV;
        final int waterOverlayUV;
        final int invProjMat;
        final int sceneDepth;
        final int sceneColor;
        final int shoreField;
        final int grid;

        ProgramUniforms(int program) {
            params = GL20.glGetUniformLocation(program, "u_SWParams");
            textureOpacity = GL20.glGetUniformLocation(program, "u_SWTextureOpacity");
            debug = GL20.glGetUniformLocation(program, "u_SWDebug");
            foamParams = GL20.glGetUniformLocation(program, "u_SWFoamParams");
            shoreParams = GL20.glGetUniformLocation(program, "u_SWShoreParams");
            gridParams = GL20.glGetUniformLocation(program, "u_SWGridParams");
            time = GL20.glGetUniformLocation(program, "u_SWTime");
            cameraMod = GL20.glGetUniformLocation(program, "u_SWCameraMod");
            depthZeroToOne = GL20.glGetUniformLocation(program, "u_SWDepthZeroToOne");
            shallowColour = GL20.glGetUniformLocation(program, "u_SWShallowColour");
            deepColour = GL20.glGetUniformLocation(program, "u_SWDeepColour");
            waterStillUV = GL20.glGetUniformLocation(program, "u_SWWaterStillUV");
            waterFlowUV = GL20.glGetUniformLocation(program, "u_SWWaterFlowUV");
            waterOverlayUV = GL20.glGetUniformLocation(program, "u_SWWaterOverlayUV");
            invProjMat = GL20.glGetUniformLocation(program, "u_SWInvProjMat");
            sceneDepth = GL20.glGetUniformLocation(program, "u_SWSceneDepth");
            sceneColor = GL20.glGetUniformLocation(program, "u_SWSceneColor");
            shoreField = GL20.glGetUniformLocation(program, "u_SWShoreField");
            grid = GL20.glGetUniformLocation(program, "u_SWGrid");
        }
    }
}
