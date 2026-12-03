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
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL45;
import org.lwjgl.opengl.GLCapabilities;

@EventBusSubscriber(
        modid = ScaryWater.MODID,
        value = Dist.CLIENT
)
public final class WaterFogRenderer {
    public static final float MODE_ABOVE_WATER = 1.0F;
    public static final float MODE_UNDERWATER = 2.0F;

    private static final ResourceLocation WATER_STILL =
            ResourceLocation.withDefaultNamespace("block/water_still");

    private static final ResourceLocation WATER_FLOW =
            ResourceLocation.withDefaultNamespace("block/water_flow");

    private static final ResourceLocation WATER_OVERLAY =
            ResourceLocation.withDefaultNamespace("block/water_overlay");

    @Nullable
    private static TextureTarget sceneCopy;

    private static boolean active = false;
    private static boolean failed = false;

    static float mode;
    static float density;
    static float shallowTint;
    static float saturation;
    static float textureOpacity;
    static float depthZeroToOne;
    static final float[] shallowColour = new float[3];
    static final float[] deepColour = new float[3];
    static final float[] stillUV = new float[4];
    static final float[] flowUV = new float[4];
    static final float[] overlayUV = new float[4];
    static float debug;

    static final float[] foamParams = new float[4];
    static float waveTime;
    static final float[] cameraWrapped = new float[3];
    static final float[] shoreParams = new float[4];
    static final float[] gridParams = new float[4];
    static final Matrix4f invProjMat = new Matrix4f();
    private static final double CAMERA_WRAP = 1024.0;
    private static final double WAVES_PER_LOOP = 600.0;

    private static boolean drewWithVanillaShader;
    private static boolean drewWithSodiumShader;
    private static boolean sodiumShaderMissingUniforms;
    private static String lastReport = "";
    private static String lastTrace = "";
    private static final StringBuilder frameTrace = new StringBuilder();
    private static boolean tracing = false;
    private static boolean warnedWrongTarget = false;
    private static int copyChecks = 0;
    private static boolean copyErrorLogged = false;

    private WaterFogRenderer() {
    }

    public static boolean isActive() {
        return active;
    }

    static int sceneDepthTexture() {
        return sceneCopy == null ? 0 : sceneCopy.getDepthTextureId();
    }

    static int sceneColorTexture() {
        return sceneCopy == null ? 0 : sceneCopy.getColorTextureId();
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();

        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            tracing = ClientConfig.SPEC.isLoaded() && ClientConfig.DEBUG_WATER_FOG.getAsBoolean();
            frameTrace.setLength(0);
        }

        if (tracing) {
            trace(stageName(stage));
        }

        if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            DistantHorizonsCompat.update(!failed && shouldApply());
            active = prepare(event.getCamera(), event.getProjectionMatrix());

            if (tracing) {
                trace("after-scene-copy[" + describeDrawState() + "]");
            }
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            active = false;
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            active = false;
            reportDiagnostics();
        }
    }

    static void trace(String step) {
        if (tracing && frameTrace.length() < 4000) {
            frameTrace.append(step).append(" > ");
        }
    }

    static boolean isTracing() {
        return tracing;
    }

    private static String stageName(RenderLevelStageEvent.Stage stage) {
        String name = stage.toString();
        int slash = name.lastIndexOf(':');
        return slash >= 0 ? name.substring(slash + 1) : name;
    }

    static void ensureWaterTarget() {
        if (Minecraft.useShaderTransparency()
                || GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != 0) {
            return;
        }

        Minecraft.getInstance().getMainRenderTarget().bindWrite(false);

        if (!warnedWrongTarget) {
            warnedWrongTarget = true;
            ScaryWater.LOGGER.warn("[Scary Water] Translucent terrain was about to be drawn into the window's "
                    + "framebuffer instead of Minecraft's main target (another mod left framebuffer 0 bound); "
                    + "rebinding the main target so water stays visible.");
        }
    }

    static String describeDrawState() {
        int drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int mainFramebuffer = Minecraft.getInstance().getMainRenderTarget().frameBufferId;
        String target = drawFramebuffer == mainFramebuffer ? "main" : "fbo#" + drawFramebuffer;

        return "target=" + target
                + " depthWrite=" + GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK)
                + " depthTest=" + GL11.glIsEnabled(GL11.GL_DEPTH_TEST)
                + " depthFunc=0x" + Integer.toHexString(GL11.glGetInteger(GL11.GL_DEPTH_FUNC))
                + " blend=" + GL11.glIsEnabled(GL11.GL_BLEND);
    }

    public static void markDrawnWithVanillaShader() {
        if (tracing) {
            trace("vanilla-water[" + describeDrawState() + "]");
        }

        drewWithVanillaShader = true;
    }

    static void markDrawnWithSodiumShader() {
        drewWithSodiumShader = true;
    }

    static void markSodiumShaderMissingUniforms() {
        sodiumShaderMissingUniforms = true;
    }

    private static void reportDiagnostics() {
        boolean enabled = ClientConfig.SPEC.isLoaded() && ClientConfig.DEBUG_WATER_FOG.getAsBoolean();

        if (enabled) {
            String path;

            if (drewWithSodiumShader) {
                path = "Sodium water shader";
            } else if (sodiumShaderMissingUniforms) {
                path = "Sodium's terrain shader WITHOUT Scary Water's code (another mod replaced it)";
            } else if (drewWithVanillaShader) {
                path = "vanilla-path water shader";
            } else {
                path = "nothing (no translucent terrain drawn while the effect was active)";
            }

            String report = "murky water " + (failed ? "failed" : shouldApply() ? "on" : "off")
                    + ", graphics " + Minecraft.getInstance().options.graphicsMode().get()
                    + ", drawn by " + path
                    + ", Distant Horizons " + (DistantHorizonsCompat.isLoaded() ? "present" : "absent");

            if (!report.equals(lastReport)) {
                ScaryWater.LOGGER.info("[Scary Water] Debug: {}", report);
                lastReport = report;
            }

            String frame = frameTrace.toString();

            if (!frame.equals(lastTrace)) {
                ScaryWater.LOGGER.info("[Scary Water] Debug frame (main fbo#{}, copy fbo#{}): {}",
                        Minecraft.getInstance().getMainRenderTarget().frameBufferId,
                        sceneCopy == null ? -1 : sceneCopy.frameBufferId,
                        frame);
                lastTrace = frame;
            }
        }

        drewWithVanillaShader = false;
        drewWithSodiumShader = false;
        sodiumShaderMissingUniforms = false;
    }

    private static boolean prepare(Camera camera, Matrix4f projectionMatrix) {
        if (failed || !shouldApply()) {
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

        invProjMat.set(projectionMatrix).invert();
        updateFrameState(camera, minecraft);

        ShaderInstance shader = WaterFogShader.get();

        if (shader != null) {
            applyTo(shader);
        }

        return true;
    }

    private static void updateFrameState(Camera camera, Minecraft minecraft) {
        mode = camera.getFluidInCamera() == FogType.WATER ? MODE_UNDERWATER : MODE_ABOVE_WATER;
        density = ClientConfig.SURFACE_FOG_DENSITY.get().floatValue();
        shallowTint = ClientConfig.SHALLOW_TINT.get().floatValue();
        saturation = ClientConfig.WATER_TEXTURE_SATURATION.get().floatValue();
        textureOpacity = ClientConfig.WATER_TEXTURE_OPACITY.get().floatValue();
        depthZeroToOne = isDepthZeroToOne() ? 1.0F : 0.0F;
        debug = ClientConfig.DEBUG_WATER_FOG.getAsBoolean() ? 1.0F : 0.0F;

        DistantWaterColour.measureTextureIfNeeded(minecraft);
        updateFoamState(camera, minecraft);

        unpackColour(ClientConfig.SHALLOW_WATER_COLOR.get(), ClientConfig.DEFAULT_SHALLOW_WATER_COLOR, shallowColour);
        unpackColour(ClientConfig.DEEP_WATER_COLOR.get(), ClientConfig.DEFAULT_DEEP_WATER_COLOR, deepColour);

        var blockAtlas = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        unpackSprite(blockAtlas.apply(WATER_STILL), stillUV);
        unpackSprite(blockAtlas.apply(WATER_FLOW), flowUV);
        unpackSprite(blockAtlas.apply(WATER_OVERLAY), overlayUV);
    }

    private static void updateFoamState(Camera camera, Minecraft minecraft) {
        float interval = ClientConfig.WAVE_INTERVAL.get().floatValue();

        foamParams[0] = ClientConfig.SHORE_FOAM_ENABLED.getAsBoolean()
                ? ClientConfig.SHORE_FOAM_OPACITY.get().floatValue()
                : 0.0F;
        foamParams[1] = ClientConfig.SHORE_FOAM_REACH.get().floatValue();
        foamParams[2] = interval;
        foamParams[3] = ClientConfig.OFFSHORE_FOAM_AMOUNT.get().floatValue();

        double seconds = 0.0;
        if (minecraft.level != null) {
            seconds = (minecraft.level.getGameTime()
                    + minecraft.getTimer().getGameTimeDeltaPartialTick(false)) / 20.0;
        }
        double loop = interval * WAVES_PER_LOOP;
        double wrapped = seconds % loop;
        int maxFps = ClientConfig.WAVE_ANIMATION_FPS.get();
        if (maxFps > 0) {
            wrapped = Math.floor(wrapped * maxFps) / maxFps;
        }
        waveTime = (float) wrapped;

        ClientConfig.WaterThicknessMode thicknessMode = ClientConfig.WATER_THICKNESS_MODE.get();
        boolean needGrid = foamParams[0] > 0.0F || thicknessMode != ClientConfig.WaterThicknessMode.OFF;

        if (foamParams[0] > 0.0F) {
            ShoreDistanceField.update(camera, minecraft.level);
        }
        if (needGrid) {
            WaterBlockGrid.update(camera, minecraft.level);
        }
        ShoreDistanceField.writeParams(camera, shoreParams);
        WaterBlockGrid.writeParams(camera, gridParams, needGrid, thicknessMode);

        var position = camera.getPosition();
        cameraWrapped[0] = (float) wrap(position.x);
        cameraWrapped[1] = (float) wrap(position.y);
        cameraWrapped[2] = (float) wrap(position.z);
    }

    private static double wrap(double value) {
        return value - Math.floor(value / CAMERA_WRAP) * CAMERA_WRAP;
    }

    private static void applyTo(ShaderInstance shader) {
        shader.setSampler("SceneDepthSampler", sceneDepthTexture());
        shader.setSampler("SceneColorSampler", sceneColorTexture());
        shader.setSampler("SWShoreSampler", ShoreDistanceField.texture());
        shader.setSampler("SWGridSampler", WaterBlockGrid.texture());

        Uniform uniform = shader.getUniform("DepthZeroToOne");
        if (uniform != null) {
            uniform.set(depthZeroToOne);
        }

        uniform = shader.getUniform("WaterStillUV");
        if (uniform != null) {
            uniform.set(stillUV[0], stillUV[1], stillUV[2], stillUV[3]);
        }

        uniform = shader.getUniform("WaterFlowUV");
        if (uniform != null) {
            uniform.set(flowUV[0], flowUV[1], flowUV[2], flowUV[3]);
        }

        uniform = shader.getUniform("WaterOverlayUV");
        if (uniform != null) {
            uniform.set(overlayUV[0], overlayUV[1], overlayUV[2], overlayUV[3]);
        }

        uniform = shader.getUniform("SurfaceFogParams");
        if (uniform != null) {
            uniform.set(density, shallowTint, saturation, mode);
        }

        uniform = shader.getUniform("SWFoamParams");
        if (uniform != null) {
            uniform.set(foamParams[0], foamParams[1], foamParams[2], foamParams[3]);
        }

        uniform = shader.getUniform("SWShoreParams");
        if (uniform != null) {
            uniform.set(shoreParams[0], shoreParams[1], shoreParams[2], shoreParams[3]);
        }

        uniform = shader.getUniform("SWGridParams");
        if (uniform != null) {
            uniform.set(gridParams[0], gridParams[1], gridParams[2], gridParams[3]);
        }

        uniform = shader.getUniform("SWTime");
        if (uniform != null) {
            uniform.set(waveTime);
        }

        uniform = shader.getUniform("SWCameraMod");
        if (uniform != null) {
            uniform.set(cameraWrapped[0], cameraWrapped[1], cameraWrapped[2]);
        }

        uniform = shader.getUniform("SWDebug");
        if (uniform != null) {
            uniform.set(debug);
        }

        uniform = shader.getUniform("TextureOpacity");
        if (uniform != null) {
            uniform.set(textureOpacity);
        }

        uniform = shader.getUniform("ShallowColour");
        if (uniform != null) {
            uniform.set(shallowColour[0], shallowColour[1], shallowColour[2]);
        }

        uniform = shader.getUniform("DeepColour");
        if (uniform != null) {
            uniform.set(deepColour[0], deepColour[1], deepColour[2]);
        }

        uniform = shader.getUniform("SWInvProjMat");
        if (uniform != null) {
            uniform.set(invProjMat);
        }
    }

    private static void unpackColour(String hex, int fallback, float[] out) {
        int rgb = ClientConfig.parseHexColor(hex, fallback);
        out[0] = ((rgb >> 16) & 0xFF) / 255.0F;
        out[1] = ((rgb >> 8) & 0xFF) / 255.0F;
        out[2] = (rgb & 0xFF) / 255.0F;
    }

    private static void unpackSprite(TextureAtlasSprite sprite, float[] out) {
        out[0] = sprite.getU0();
        out[1] = sprite.getV0();
        out[2] = sprite.getU1();
        out[3] = sprite.getV1();
    }

    private static boolean isDepthZeroToOne() {
        GLCapabilities capabilities = GL.getCapabilities();

        if (!capabilities.OpenGL45 && !capabilities.GL_ARB_clip_control) {
            return false;
        }

        return GL11.glGetInteger(GL45.GL_CLIP_DEPTH_MODE) == GL45.GL_ZERO_TO_ONE;
    }

    static boolean shouldApply() {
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

        boolean checkErrors = copyChecks < 3 || ClientConfig.DEBUG_WATER_FOG.getAsBoolean();

        if (checkErrors) {
            while (GL11.glGetError() != GL11.GL_NO_ERROR) {
            }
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

        if (checkErrors) {
            copyChecks++;
            int error = GL11.glGetError();

            if (error != GL11.GL_NO_ERROR && !copyErrorLogged) {
                copyErrorLogged = true;
                ScaryWater.LOGGER.warn(
                        "[Scary Water] Copying the scene failed with GL error 0x{} (main depth format 0x{}, copy depth format 0x{}).",
                        Integer.toHexString(error),
                        Integer.toHexString(depthFormat(main.getDepthTextureId())),
                        Integer.toHexString(depthFormat(sceneCopy.getDepthTextureId()))
                );
            }
        }

        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
    }

    private static int depthFormat(int texture) {
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager._bindTexture(texture);
        int format = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_INTERNAL_FORMAT);
        GlStateManager._bindTexture(previous);
        return format;
    }
}
