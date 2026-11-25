package net.modzyyy.scarywater;

import net.neoforged.neoforge.common.ModConfigSpec;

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
