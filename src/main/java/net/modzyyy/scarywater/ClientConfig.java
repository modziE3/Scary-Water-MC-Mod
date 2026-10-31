package net.modzyyy.scarywater;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client-only settings. Kept separate from {@link Config} (COMMON) because
 * rendering options are per-player and should never be synced or required
 * on a dedicated server.
 */
public class ClientConfig {

    private static final ModConfigSpec.Builder BUILDER =
            new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue WATER_FOG_ENABLED =
            BUILDER
                    .comment("Whether the realistic underwater fog is enabled.")
                    .define("waterFogEnabled", true);

    public static final ModConfigSpec.BooleanValue APPLY_WITH_SHADER_PACKS =
            BUILDER
                    .comment(
                            "If false (default), all of this mod's water rendering changes are skipped whenever",
                            "a shader pack (Iris / OptiFine) is active, so the shader pack's own water is left alone.",
                            "Set to true to apply them even with a shader pack."
                    )
                    .define("applyWithShaderPacks", false);

    public static final ModConfigSpec.DoubleValue WATER_VISIBILITY =
            BUILDER
                    .comment(
                            "Distance in blocks at which underwater terrain is completely hidden by fog.",
                            "Lower values make the water murkier. Murky biomes (swamps, mangroves) see less."
                    )
                    .defineInRange("waterVisibility", 24.0, 2.0, 128.0);

    public static final ModConfigSpec.DoubleValue CONDUIT_VISIBILITY_MULTIPLIER =
            BUILDER
                    .comment("Multiplier applied to water visibility while the player has Conduit Power.")
                    .defineInRange("conduitVisibilityMultiplier", 2.0, 1.0, 8.0);

    public static final ModConfigSpec.DoubleValue DEPTH_DARKENING =
            BUILDER
                    .comment(
                            "How strongly the fog colour darkens as the camera goes deeper (or is covered from the sky).",
                            "0 = fog colour never darkens, 1 = fog goes fully black where no sky light reaches."
                    )
                    .defineInRange("depthDarkening", 0.7, 0.0, 1.0);

    // Water surface opacity (seen from above)
    public static final ModConfigSpec.BooleanValue SURFACE_OPACITY_ENABLED =
            BUILDER
                    .comment(
                            "Whether the water surface becomes more opaque over deep water, hiding the seabed",
                            "and the sky behind distant water. Has no effect with Sodium, which replaces",
                            "Minecraft's water renderer."
                    )
                    .define("surfaceOpacityEnabled", true);

    public static final ModConfigSpec.DoubleValue SURFACE_OPACITY_START_DEPTH =
            BUILDER
                    .comment("Water depth in blocks at which the surface starts to become more opaque.")
                    .defineInRange("surfaceOpacityStartDepth", 2.0, 0.0, 64.0);

    public static final ModConfigSpec.DoubleValue SURFACE_OPAQUE_DEPTH =
            BUILDER
                    .comment("Water depth in blocks at which the surface reaches its maximum opacity.")
                    .defineInRange("surfaceOpaqueDepth", 14.0, 1.0, 64.0);

    public static final ModConfigSpec.IntValue SURFACE_EXTRA_LAYERS =
            BUILDER
                    .comment(
                            "Maximum number of extra translucent layers stacked on deep water.",
                            "0 = no change from vanilla, 1 = noticeably more opaque, 2 = nearly opaque (default),",
                            "3-4 = effectively opaque. Each layer adds some rendering cost over deep water."
                    )
                    .defineInRange("surfaceExtraLayers", 2, 0, 4);

    static final ModConfigSpec SPEC =
            BUILDER.build();

    /**
     * Shared gate for every rendering change in this mod: false while a shader pack
     * is active, unless the player has opted in.
     */
    public static boolean shaderPackAllowsEffects() {
        return APPLY_WITH_SHADER_PACKS.getAsBoolean()
                || !ShaderCompat.isShaderPackActive();
    }
}
