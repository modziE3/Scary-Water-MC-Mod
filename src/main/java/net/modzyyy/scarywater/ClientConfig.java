package net.modzyyy.scarywater;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ClientConfig {
    public enum WaterThicknessMode {
        OFF,
        SIDES_ONLY,
        FULL
    }

    private static final ModConfigSpec.Builder BUILDER =
            new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue WATER_FOG_ENABLED =
            BUILDER
                    .comment("Whether the realistic underwater fog is enabled.")
                    .define("waterFogEnabled", true);

    public static final ModConfigSpec.BooleanValue APPLY_WITH_SHADER_PACKS =
            BUILDER
                    .comment(
                            "If false (default), the fog changes are skipped whenever a shader pack",
                            "(Iris / OptiFine) is active, so the shader pack's own water is left alone.",
                            "Set to true to apply the fog even with a shader pack."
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

    public static final ModConfigSpec.BooleanValue SURFACE_FOG_ENABLED =
            BUILDER
                    .comment(
                            "Whether water looks murky when viewed from above the surface.",
                            "Deep water hides the seabed, and the sky can no longer be seen through the ocean at the horizon."
                    )
                    .define("surfaceFogEnabled", true);

    public static final ModConfigSpec.EnumValue<WaterThicknessMode> WATER_THICKNESS_MODE =
            BUILDER
                    .comment(
                            "Controls the 3D water thickness raymarcher used for waterfalls and floating water.",
                            "OFF = disabled (best GPU performance; uses scene depth only).",
                            "SIDES_ONLY = only on vertical water faces (waterfalls/walls).",
                            "FULL = all water faces (original behaviour, heaviest on GPU)."
                    )
                    .defineEnum("waterThicknessMode", WaterThicknessMode.OFF);

    public static final ModConfigSpec.DoubleValue SURFACE_FOG_DENSITY =
            BUILDER
                    .comment(
                            "How quickly water becomes opaque with depth when viewed from above.",
                            "At 0.25, about 4 blocks of water hide 63% of what is behind it, and 12 blocks hide 95%."
                    )
                    .defineInRange("surfaceFogDensity", 0.25, 0.01, 2.0);

    public static final ModConfigSpec.ConfigValue<String> SHALLOW_WATER_COLOR =
            BUILDER
                    .comment(
                            "Colour that water tints whatever is under it, in hexadecimal RGB format, e.g. #5AD2F0.",
                            "This is the colour of clear shallow water over sand."
                    )
                    .define("shallowWaterColor", "#5AD2F0");

    public static final ModConfigSpec.ConfigValue<String> DEEP_WATER_COLOR =
            BUILDER
                    .comment(
                            "Colour of very deep water, where the seabed can no longer be seen,",
                            "in hexadecimal RGB format, e.g. #0E3A2C."
                    )
                    .define("deepWaterColor", "#0E3A2C");

    public static final ModConfigSpec.DoubleValue SHALLOW_TINT =
            BUILDER
                    .comment(
                            "How strongly water tints what is under it with the shallow colour.",
                            "0 = no tint (only darkens with depth), higher = stronger and faster tint."
                    )
                    .defineInRange("shallowTint", 0.4, 0.0, 2.0);

    public static final ModConfigSpec.DoubleValue WATER_TEXTURE_OPACITY =
            BUILDER
                    .comment(
                            "Opacity of the vanilla water texture on the surface, relative to vanilla.",
                            "Lower lets the water colour underneath show through more."
                    )
                    .defineInRange("waterTextureOpacity", 0.5, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue WATER_TEXTURE_SATURATION =
            BUILDER
                    .comment(
                            "Saturation of the vanilla water texture on the surface.",
                            "1 = vanilla blue, 0 = fully grey."
                    )
                    .defineInRange("waterTextureSaturation", 0.2, 0.0, 1.0);

    public static final ModConfigSpec.BooleanValue FIX_SURFACE_CLIPPING =
            BUILDER
                    .comment(
                            "Fixes the vanilla bug where, with your eye right at the water surface, the surface is",
                            "clipped away and you can see through the water. Keeps the camera a hair above or below it."
                    )
                    .define("fixWaterSurfaceClipping", true);

    public static final ModConfigSpec.BooleanValue SHORE_FOAM_ENABLED =
            BUILDER
                    .comment("Whether pixel-art foam rolls in towards shores, seen from above the water.")
                    .define("shoreFoamEnabled", true);

    public static final ModConfigSpec.DoubleValue SHORE_FOAM_OPACITY =
            BUILDER
                    .comment("How opaque the shore foam is. 0 = invisible, 1 = solid white.")
                    .defineInRange("shoreFoamOpacity", 0.85, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue SHORE_FOAM_REACH =
            BUILDER
                    .comment(
                            "How far from the shore, in blocks, waves start foaming on their way in."
                    )
                    .defineInRange("shoreFoamReach", 7.0, 1.0, 15.0);

    public static final ModConfigSpec.DoubleValue OFFSHORE_FOAM_AMOUNT =
            BUILDER
                    .comment(
                            "How much drifting foam covers open water away from the shore.",
                            "0 = none, 1 = a lot."
                    )
                    .defineInRange("offshoreFoamAmount", 0.4, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue WAVE_INTERVAL =
            BUILDER
                    .comment("Seconds between waves reaching the shore.")
                    .defineInRange("waveInterval", 6.0, 1.0, 30.0);

    public static final ModConfigSpec.IntValue WAVE_ANIMATION_FPS =
            BUILDER
                    .comment(
                            "Maximum animation frames per second for waves and foam.",
                            "0 = uncapped (smooth every frame)."
                    )
                    .defineInRange("waveAnimationFps", 0, 0, 120);

    public static final ModConfigSpec.BooleanValue DH_OPAQUE_WATER =
            BUILDER
                    .comment(
                            "If true (default), Distant Horizons' Transparency option is switched to Disabled while murky water is on.",
                            "DH's transparency pass can hide nearby water on Fast/Fancy graphics, and opaque far water",
                            "matches the murky near water. The override is not saved to DH's own config file."
                    )
                    .define("distantHorizonsOpaqueWater", true);

    public static final ModConfigSpec.BooleanValue DEBUG_WATER_FOG =
            BUILDER
                    .comment(
                            "Debug view for murky water. Water drawn by Scary Water shows magenta, or red where the",
                            "measured water depth is zero. Also logs which renderer drew the water and any copy errors."
                    )
                    .define("debugWaterFog", false);

    public static final int DEFAULT_SHALLOW_WATER_COLOR = 0x5AD2F0;
    public static final int DEFAULT_DEEP_WATER_COLOR = 0x0E3A2C;

        public static int parseHexColor(String hex, int fallback) {
        try {
            String digits = hex.trim();

            if (digits.startsWith("#")) {
                digits = digits.substring(1);
            }

            if (digits.length() != 6) {
                return fallback;
            }

            return Integer.parseInt(digits, 16);
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    public static final ModConfigSpec SPEC =
            BUILDER.build();
}
