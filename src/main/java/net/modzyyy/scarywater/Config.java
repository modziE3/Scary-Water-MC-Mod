package net.modzyyy.scarywater;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    private static final ModConfigSpec.Builder BUILDER =
            new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLED =
            BUILDER
                    .comment("Whether the scary water jump restriction is enabled.")
                    .define("realisticSwimmingEnabled", true);

    public static final ModConfigSpec.DoubleValue ALLOWED_EYE_HEIGHT =
            BUILDER
                    .comment("How far above the water surface the player's eyes can be while jumping.")
                    .defineInRange("allowedEyeHeight", 0.30, 0.0, 10.0);

    public static final ModConfigSpec.BooleanValue STAMINA_ENABLED =
            BUILDER
                    .comment("Whether swimming stamina is enabled.")
                    .define("staminaEnabled", true);

    public static final ModConfigSpec.DoubleValue MAX_STAMINA =
            BUILDER
                    .comment(
                            "Maximum swimming stamina. This is the base value of the scarywater:max_swim_stamina",
                            "attribute, so gear and effects can add to it."
                    )
                    .defineInRange("maxStamina", 100.0, 1.0, 10000.0);

    public static final ModConfigSpec.DoubleValue BOBBING_DRAIN =
            BUILDER
                    .comment("Stamina drained per second while bobbing/treading water.")
                    .defineInRange("bobbingDrain", 2.0, 0.0, 1000.0);

    public static final ModConfigSpec.DoubleValue SWIMMING_DRAIN =
            BUILDER
                    .comment("Stamina drained per second while actively swimming.")
                    .defineInRange("swimmingDrain", 10.0, 0.0, 1000.0);

    public static final ModConfigSpec.DoubleValue STAMINA_REGEN =
            BUILDER
                    .comment("Stamina regained per second while out of water.")
                    .defineInRange(
                            "swimmingStaminaRegeneration",
                            15.0,
                            0.1,
                            2000.0
                    );

    public static final ModConfigSpec.ConfigValue<String> STAMINA_COLOR =
            BUILDER
                    .comment("Colour of the stamina bar in hexadecimal RGB format, e.g. #55FF55.")
                    .define("staminaColor", "#03C0FF");

    public static final ModConfigSpec.DoubleValue GROUND_REGEN =
            BUILDER
                    .comment(
                            "Stamina regained per second while in water but standing on the bottom",
                            "(touching the ground). Nothing drains while standing."
                    )
                    .defineInRange("groundStaminaRegeneration", 4.0, 0.0, 2000.0);

    public static final ModConfigSpec.DoubleValue AQUA_AFFINITY_REGEN =
            BUILDER
                    .comment(
                            "Stamina regained per second with Aqua Affinity while floating still in water,",
                            "even off the ground. 0 = Aqua Affinity does nothing for stamina."
                    )
                    .defineInRange("aquaAffinityStaminaRegeneration", 3.0, 0.0, 2000.0);

    public static final ModConfigSpec.DoubleValue RESPIRATION_DRAIN_REDUCTION =
            BUILDER
                    .comment(
                            "How much each level of Respiration slows stamina drain. Drain is divided by",
                            "(1 + this x level), so at 0.33 Respiration III halves it. Counts the vanilla",
                            "oxygen_bonus attribute, so other mods' breathing gear counts too. 0 = no effect."
                    )
                    .defineInRange("respirationDrainReduction", 0.33, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue DOLPHINS_GRACE_REGEN =
            BUILDER
                    .comment(
                            "Stamina regained per second while you have Dolphin's Grace, even while swimming.",
                            "Nothing drains while it lasts. 0 = Dolphin's Grace does nothing for stamina."
                    )
                    .defineInRange("dolphinsGraceStaminaRegeneration", 25.0, 0.0, 2000.0);

    public static final ModConfigSpec.BooleanValue DIVING_GEAR_NO_STAMINA =
            BUILDER
                    .comment(
                            "With a diving helmet on (item tag scarywater:diving_helmets, which includes Create's),",
                            "stamina isn't used while your head is underwater, and the bar is hidden there.",
                            "Create's helmets also need a backtank with air left."
                    )
                    .define("divingGearNoStamina", true);

    public static final ModConfigSpec.DoubleValue EASIER_SWIMMING_MULTIPLIER =
            BUILDER
                    .comment(
                            "Swimming drain multiplier while wearing an item tagged scarywater:easier_swimming",
                            "(by default the Artifacts mod's Flippers)."
                    )
                    .defineInRange("easierSwimmingDrainMultiplier", 0.5, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue EASIER_TREADING_MULTIPLIER =
            BUILDER
                    .comment(
                            "Treading/bobbing drain multiplier while wearing an item tagged scarywater:easier_treading",
                            "(by default the Artifacts mod's Snorkel, which lets you rest face down)."
                    )
                    .defineInRange("easierTreadingDrainMultiplier", 0.5, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue BOAT_WATER_SPEED =
            BUILDER
                    .comment(
                            "Boat speed on water, relative to vanilla (1 = vanilla). Slightly slower by default",
                            "so other transport, such as Create Aeronautics boats, is worth building."
                    )
                    .defineInRange("boatWaterSpeed", 0.8, 0.05, 4.0);

    public static final ModConfigSpec.DoubleValue BOAT_LAND_SPEED =
            BUILDER
                    .comment("Boat speed on land and ice, relative to vanilla (1 = vanilla, so ice roads are unchanged).")
                    .defineInRange("boatLandSpeed", 1.0, 0.05, 4.0);

    public enum StaminaBarStyle {
        XP_BAR,
        BOSS_BAR,
        ACTION_BAR,
        NONE
    }

    public static final ModConfigSpec.BooleanValue VANILLA_CLIENT_ENFORCEMENT =
            BUILDER
                    .comment(
                            "For players who join without Scary Water installed: enforce low treading and exhaustion",
                            "from the server, by briefly raising their gravity in water. Players with the mod installed",
                            "are handled by their own client and aren't affected by this."
                    )
                    .define("vanillaClientEnforcement", true);

    public static final ModConfigSpec.EnumValue<StaminaBarStyle> VANILLA_CLIENT_STAMINA_BAR =
            BUILDER
                    .comment(
                            "How players who join without Scary Water installed see their swim stamina.",
                            "XP_BAR shows it in the experience bar while it's in use (like the mod's own bar),",
                            "BOSS_BAR shows a bar at the top of the screen, ACTION_BAR shows it above the hotbar."
                    )
                    .defineEnum("vanillaClientStaminaBar", StaminaBarStyle.XP_BAR);

    static final ModConfigSpec SPEC =
            BUILDER.build();
}
